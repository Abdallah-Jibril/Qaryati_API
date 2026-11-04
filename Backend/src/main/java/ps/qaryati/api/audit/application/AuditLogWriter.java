package ps.qaryati.api.audit.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.*;
import ps.qaryati.api.audit.domain.*;
import ps.qaryati.api.audit.infrastructure.AuditLogRepository;
import tools.jackson.databind.ObjectMapper;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class AuditLogWriter
{
    private final AuditLogRepository repository;
    private final ObjectMapper mapper;

    @Transactional(propagation = Propagation.MANDATORY)
    public void write(AuditContext context, AuditEvent event, Object before, Object after)
    {
        repository.insert(new AuditLog(context, event,
                before == null ? null : mapper.writeValueAsString(before),
                after == null ? null : mapper.writeValueAsString(after),
                mapper.writeValueAsString(Map.of("eventKind", event.eventKind()))));
    }
}
