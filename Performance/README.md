# Qaryati performance benchmark

The k6 scenarios cover public catalog reads, authenticated draft creation and updates, and Excel audit exports. The test database is seeded with 12 synthetic editors, one synthetic administrator, a reference source, and 8,000 audit events. The benchmark communicates only with the isolated backend on loopback.

## Results

Measured on 3 December 2026 using k6 2.4.0, Java 25, and PostgreSQL 18 on Docker Desktop. The backend containers each used two CPUs and a 256 MiB JVM heap limit. The baseline backend is from commit `58711ba`. The candidate changes only the handling of temporary Excel sheet data.

| Scenario | Virtual users | Requests | Mean latency | p95 latency | Requests/s | Errors |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Catalog list, name search, and village details | 12 | 2,280 | 5.16 ms | 8.14 ms | 113.39 | 0% |
| Authenticated draft creation and updates | 8 | 1,360 | 17.37 ms | 22.91 ms | 66.11 | 0% |

The Excel comparison used the same 8,000 matching rows per request. Two virtual users ran each variant for 15 seconds, three times, with alternating execution order across pairs. Both variants had an eight-second warm-up. The values in each performance column are the median of the three run-level measurements.

| Excel export | Mean latency | p95 latency | Requests/s | Errors across all runs |
| --- | ---: | ---: | ---: | ---: |
| Before | 244.55 ms | 292.48 ms | 8.12 | 0 of 360 |
| After | 190.69 ms | 241.47 ms | 10.42 | 0 of 482 |

The median p95 fell **17.4%** and median throughput rose **28.3%**. The three p95 values were 323.83, 288.76, and 292.48 ms before the change, and 241.47, 254.00, and 226.68 ms after it.

### Bottleneck and trade-off

The baseline compressed the temporary sheet XML as gzip. POI then read it back and wrote it into the compressed XLSX package. After a pilot measured about 500 ms p95 for an 8,000-row run, we isolated that extra compression step with a before-and-after comparison. The change keeps the streaming worksheet and existing 10,000-row export cap. It uses more transient disk space while generating each workbook and reduces CPU work during export. Both downloaded workbooks contained 8,000 data rows and had identical worksheet, workbook, and style XML. These measurements describe a warmed local workload. [Apache POI documentation](https://poi.apache.org/apidocs/dev/org/apache/poi/xssf/streaming/SXSSFWorkbook.html#setCompressTempFiles-boolean-)

## Reproduce on Windows

Use a fresh PowerShell window with Docker Desktop and k6 running. From the repository root, build both images and create the disposable PostgreSQL instance.

```powershell
git worktree add --detach ../Qaryati-k6-baseline 58711ba
docker build -t qaryati-k6:baseline ../Qaryati-k6-baseline
docker build -t qaryati-k6:candidate .

docker network create qaryati-k6-final
docker run -d --name qaryati-k6-final-db --network qaryati-k6-final `
  -e POSTGRES_DB=qaryati_k6 -e POSTGRES_PASSWORD=k6-local-db postgres:18-alpine
docker exec qaryati-k6-final-db pg_isready -U postgres -d qaryati_k6
```

Once PostgreSQL accepts connections, generate keys for the test services and start the baseline. Both services use the same resource settings and database.

```powershell
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
$key = New-Object byte[] 32
$rng.GetBytes($key)
$env:JWT_SECRET = [Convert]::ToBase64String($key)
$rng.GetBytes($key)
$env:PASSWORD_SETUP_ENCRYPTION_KEY = [Convert]::ToBase64String($key)
$rng.Dispose()

function Start-QaryatiBenchmark($Variant, $Port) {
    docker run -d --name "qaryati-k6-final-$Variant" --network qaryati-k6-final --cpus 2 `
      -p "127.0.0.1:${Port}:8081" `
      -e 'DB_URL=jdbc:postgresql://qaryati-k6-final-db:5432/qaryati_k6' `
      -e DB_USERNAME=postgres -e DB_PASSWORD=k6-local-db `
      -e JWT_SECRET -e PASSWORD_SETUP_ENCRYPTION_KEY `
      -e QARYATI_PASSWORD_EMAIL_WORKER_ENABLED=false `
      -e 'JAVA_TOOL_OPTIONS=-Xms128m -Xmx256m -XX:ActiveProcessorCount=2' "qaryati-k6:$Variant"
}

Start-QaryatiBenchmark baseline 18132
```

Wait until the baseline's [governorates endpoint](http://127.0.0.1:18132/api/v1/geography/governorates) returns HTTP 200. Then load the fixture and start the candidate.

```powershell
Get-Content Performance/fixture.sql -Raw |
    docker exec -i qaryati-k6-final-db psql -X -U postgres -d qaryati_k6 -v ON_ERROR_STOP=1
Start-QaryatiBenchmark candidate 18133
```

After the candidate's [governorates endpoint](http://127.0.0.1:18133/api/v1/geography/governorates) is ready, run the scenarios sequentially. The duration and virtual user counts below are the ones used for the final measurements. Run the write scenario once per fresh fixture so that every virtual user starts by creating a draft.

```powershell
$env:TEST_PASSWORD = 'K6-Local-Only-2026!'
$env:K6_NO_USAGE_REPORT = 'true'

function Invoke-QaryatiBenchmark($Port, $Mode, $Users, $Duration, $Name) {
    $env:QARYATI_TEST_URL = "http://127.0.0.1:$Port"
    $env:MODE = $Mode
    $env:USERS = [string]$Users
    $env:DURATION = $Duration
    $env:RESULT_PATH = Join-Path ([IO.Path]::GetTempPath()) "$Name.json"
    k6 run --quiet Performance/load.js
    if ($LASTEXITCODE -ne 0) { throw "k6 failed for $Name" }
}

Invoke-QaryatiBenchmark 18132 excel 2 8s  qaryati-warm-baseline
Invoke-QaryatiBenchmark 18133 excel 2 8s  qaryati-warm-candidate
Invoke-QaryatiBenchmark 18132 excel 2 15s qaryati-excel-baseline-1
Invoke-QaryatiBenchmark 18133 excel 2 15s qaryati-excel-candidate-1
Invoke-QaryatiBenchmark 18133 excel 2 15s qaryati-excel-candidate-2
Invoke-QaryatiBenchmark 18132 excel 2 15s qaryati-excel-baseline-2
Invoke-QaryatiBenchmark 18132 excel 2 15s qaryati-excel-baseline-3
Invoke-QaryatiBenchmark 18133 excel 2 15s qaryati-excel-candidate-3
Invoke-QaryatiBenchmark 18133 read 12 8s  qaryati-warm-read
Invoke-QaryatiBenchmark 18133 read 12 20s qaryati-read
Invoke-QaryatiBenchmark 18133 write 8 20s qaryati-write
```

Remove the benchmark containers and their disposable database volume after collecting the results.

```powershell
docker rm -f -v qaryati-k6-final-baseline qaryati-k6-final-candidate qaryati-k6-final-db
docker network rm qaryati-k6-final
```
