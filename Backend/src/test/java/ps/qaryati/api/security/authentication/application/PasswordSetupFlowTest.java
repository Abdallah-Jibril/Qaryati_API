package ps.qaryati.api.security.authentication.application;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import ps.qaryati.api.security.authentication.domain.PasswordResetCode;
import ps.qaryati.api.security.authentication.domain.PasswordResetCodeStatus;
import ps.qaryati.api.security.authentication.domain.PasswordSetupEmailJob;
import ps.qaryati.api.security.authentication.domain.PasswordSetupEmailJobStatus;
import ps.qaryati.api.security.authentication.infrastructure.PasswordResetCodeRepository;
import ps.qaryati.api.security.authentication.infrastructure.PasswordSetupEmailJobRepository;
import ps.qaryati.api.security.authentication.infrastructure.PasswordSetupEmailSender;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PasswordSetupFlowTest
{
    @Test
    void initialSetupPersistsHashAndEncryptedJobForSameCode()
    {
        PasswordResetCodeRepository codes = mock(PasswordResetCodeRepository.class);
        PasswordSetupEmailJobRepository jobs = mock(PasswordSetupEmailJobRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        PasswordSetupCodeCipher cipher = new PasswordSetupCodeCipher(new byte[32]);
        UUID codeId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(encoder.encode(anyString())).thenReturn("encoded-code");
        when(codes.save(any())).thenAnswer(invocation -> {
            PasswordResetCode code = invocation.getArgument(0);
            ReflectionTestUtils.setField(code, "id", codeId);
            return code;
        });
        PasswordSetupServiceImpl service = new PasswordSetupServiceImpl(codes, jobs, cipher, encoder);
        Instant before = Instant.now();
        service.scheduleInitialPasswordSetup(userId);

        ArgumentCaptor<String> plaintext = ArgumentCaptor.forClass(String.class);
        verify(encoder).encode(plaintext.capture());
        assertTrue(plaintext.getValue().matches("\\d{6}"));
        ArgumentCaptor<PasswordResetCode> code = ArgumentCaptor.forClass(PasswordResetCode.class);
        verify(codes).save(code.capture());
        assertEquals(userId, code.getValue().getUserId());
        assertEquals("encoded-code", code.getValue().getCodeHash());
        assertFalse(code.getValue().getExpiresAt().isBefore(before.plusSeconds(1200)));
        ArgumentCaptor<PasswordSetupEmailJob> job = ArgumentCaptor.forClass(PasswordSetupEmailJob.class);
        verify(jobs).save(job.capture());
        assertEquals(codeId, job.getValue().getPasswordResetCodeId());
        assertEquals(plaintext.getValue(), cipher.decrypt(job.getValue().getEncryptedCode(), job.getValue().getEncryptionNonce()));
    }

    @Test
    void encryptionRoundTripAndTamperDetection()
    {
        PasswordSetupCodeCipher cipher = new PasswordSetupCodeCipher(new byte[32]);
        PasswordSetupCodeCipher.EncryptedCode encrypted = cipher.encrypt("001234");
        assertEquals("001234", cipher.decrypt(encrypted.ciphertext(), encrypted.nonce()));
        byte[] tampered = encrypted.ciphertext();
        tampered[0] ^= 1;
        byte[] nonce = encrypted.nonce();
        assertThrows(IllegalStateException.class, () -> cipher.decrypt(tampered, nonce));
        assertEquals("EncryptedCode[redacted]", encrypted.toString());
    }

    @Test
    void failedVerificationRevokesCodeOnFifthAttempt()
    {
        Instant now = Instant.now();
        PasswordResetCode code = new PasswordResetCode(UUID.randomUUID(), "hash", now.plusSeconds(1200));
        for (int attempt = 0; attempt < 4; attempt++)
        {
            code.recordFailedVerification(now);
        }
        assertEquals(PasswordResetCodeStatus.ACTIVE, code.getStatus());
        code.recordFailedVerification(now);
        assertEquals(PasswordResetCodeStatus.REVOKED, code.getStatus());
        assertEquals(5, code.getFailedVerificationAttempts());
        assertThrows(IllegalStateException.class, () -> code.recordFailedVerification(now));
    }

    @Test
    void retryScheduleRespectsAttemptTimesAndExpiry()
    {
        Instant start = Instant.parse("2026-01-01T00:00:00Z");
        Instant expiry = start.plus(20, ChronoUnit.MINUTES);
        assertEquals(start.plusSeconds(60), PasswordSetupEmailRetrySchedule.nextAttemptAt(start, 1, expiry, start).orElseThrow());
        assertEquals(start.plusSeconds(300), PasswordSetupEmailRetrySchedule.nextAttemptAt(start, 2, expiry, start).orElseThrow());
        assertEquals(start.plusSeconds(900), PasswordSetupEmailRetrySchedule.nextAttemptAt(start, 3, expiry, start).orElseThrow());
        assertTrue(PasswordSetupEmailRetrySchedule.nextAttemptAt(start, 4, expiry, start).isEmpty());
        assertTrue(PasswordSetupEmailRetrySchedule.nextAttemptAt(start, 1, expiry, expiry).isEmpty());
    }

    @Test
    void expiredLeaseIsRescheduledWithoutClaimingAnotherJob()
    {
        PasswordSetupEmailJobRepository jobs = mock(PasswordSetupEmailJobRepository.class);
        PasswordResetCodeRepository codes = mock(PasswordResetCodeRepository.class);
        StaffUserRepository users = mock(StaffUserRepository.class);
        PasswordSetupEmailJobClaimService service = new PasswordSetupEmailJobClaimService(jobs, codes, users);
        Instant start = Instant.now().minusSeconds(120);
        UUID codeId = UUID.randomUUID();
        PasswordSetupEmailJob job = new PasswordSetupEmailJob(codeId, new byte[] {1}, new byte[] {2}, start);
        job.claim(start, start.plusSeconds(30));
        PasswordResetCode code = new PasswordResetCode(UUID.randomUUID(), "hash", Instant.now().plusSeconds(900));
        when(jobs.findExpiredProcessingJob(any())).thenReturn(Optional.of(job));
        when(codes.findById(codeId)).thenReturn(Optional.of(code));

        assertTrue(service.claimNext().isEmpty());
        assertEquals(PasswordSetupEmailJobStatus.PENDING, job.getStatus());
        assertEquals(start.plusSeconds(60), job.getNextAttemptAt());
        verify(jobs).save(job);
        verify(jobs, never()).findReadyJob(any());
    }

    @Test
    void workerSendsAndMarksJobAsSent()
    {
        PasswordSetupEmailJobClaimService jobs = mock(PasswordSetupEmailJobClaimService.class);
        PasswordSetupCodeCipher cipher = new PasswordSetupCodeCipher(new byte[32]);
        PasswordSetupEmailSender sender = mock(PasswordSetupEmailSender.class);
        PasswordSetupCodeCipher.EncryptedCode encrypted = cipher.encrypt("001234");
        UUID jobId = UUID.randomUUID();
        Instant now = Instant.now();
        var job = new PasswordSetupEmailJobClaimService.ClaimedEmailJob(jobId, 1, "editor@example.com",
                encrypted.ciphertext(), encrypted.nonce(), now, now.plusSeconds(1200));
        when(jobs.claimNext()).thenReturn(Optional.of(job));

        new PasswordSetupEmailWorker(jobs, cipher, sender).processNext();

        verify(sender).sendPasswordSetupCode("editor@example.com", "001234");
        verify(jobs).markSent(jobId, 1);
    }

    @Test
    void workerRetriesMailFailureButNotAuthenticationFailure()
    {
        PasswordSetupEmailJobClaimService jobs = mock(PasswordSetupEmailJobClaimService.class);
        PasswordSetupCodeCipher cipher = new PasswordSetupCodeCipher(new byte[32]);
        PasswordSetupEmailSender sender = mock(PasswordSetupEmailSender.class);
        PasswordSetupCodeCipher.EncryptedCode encrypted = cipher.encrypt("123456");
        UUID jobId = UUID.randomUUID();
        Instant now = Instant.now();
        var job = new PasswordSetupEmailJobClaimService.ClaimedEmailJob(jobId, 1, "editor@example.com",
                encrypted.ciphertext(), encrypted.nonce(), now, now.plusSeconds(1200));
        when(jobs.claimNext()).thenReturn(Optional.of(job));
        doThrow(new MailSendException("unavailable"))
                .doThrow(new MailAuthenticationException("invalid credentials"))
                .when(sender).sendPasswordSetupCode("editor@example.com", "123456");
        PasswordSetupEmailWorker worker = new PasswordSetupEmailWorker(jobs, cipher, sender);
        worker.processNext();
        worker.processNext();
        verify(jobs).markSendFailure(jobId, 1, true);
        verify(jobs).markSendFailure(jobId, 1, false);
        verify(jobs, never()).markSent(any(), anyInt());
    }
}
