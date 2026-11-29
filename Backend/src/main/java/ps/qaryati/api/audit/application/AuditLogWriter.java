package ps.qaryati.api.audit.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.*;
import ps.qaryati.api.audit.domain.*;
import ps.qaryati.api.audit.infrastructure.AuditLogRepository;
import tools.jackson.databind.ObjectMapper;
import java.util.Map;

/** Appends an audit event within the caller's transaction so the event shares the mutation's commit or rollback. */
@Component
@RequiredArgsConstructor
public class AuditLogWriter
{
    private final AuditLogRepository repository;
    private final ObjectMapper mapper;

    /**
     * Appends one audit event within the transaction that owns the logged change.
     *
     * @param context the caller, target, and tracing data for the operation
     * @param event the event supplied to this operation
     * @param before the state before the recorded action
     * @param after the state after the recorded action
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void write(AuditContext context, AuditEvent event, Object before, Object after)
    {
        repository.insert(new AuditLog(context, event,
                before == null ? null : mapper.writeValueAsString(before),
                after == null ? null : mapper.writeValueAsString(after),
                mapper.writeValueAsString(Map.of("eventKind", event.eventKind()))));
    }
}
