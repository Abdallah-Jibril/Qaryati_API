package ps.qaryati.api.audit.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.*;
import ps.qaryati.api.audit.domain.AuditLog;
import ps.qaryati.api.audit.infrastructure.AuditLogRepository;
import tools.jackson.databind.ObjectMapper;
import java.util.*;

@Component
@RequiredArgsConstructor
public class AuditLogWriter
{
    private final AuditLogRepository repository;
    private final ObjectMapper mapper;

    @Transactional(propagation = Propagation.MANDATORY)
    public void write(UUID editor, UUID village, UUID request, String action, String entityType,
                      UUID entityId, Object before, Object after, String event, String correlation)
    {
        repository.insert(new AuditLog(editor, village, request, action, entityType, entityId,
                before == null ? null : mapper.writeValueAsString(before),
                after == null ? null : mapper.writeValueAsString(after),
                mapper.writeValueAsString(Map.of("eventKind", event)), correlation));
    }
}
