package com.citypulse.backend.audit.service;

import com.citypulse.backend.audit.entity.AuditEvent;
import com.citypulse.backend.audit.repository.AuditEventRepository;
import com.citypulse.backend.auth.entity.User;
import com.citypulse.backend.auth.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

@Service
public class AuditService {

    private final AuditEventRepository auditEventRepository;
    private final UserRepository userRepository;

    public AuditService(AuditEventRepository auditEventRepository, UserRepository userRepository) {
        this.auditEventRepository = auditEventRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void log(UUID actorId, String action, String resourceType, UUID resourceId,
                    Map<String, Object> oldValue, Map<String, Object> newValue) {
        AuditEvent event = new AuditEvent();
        if (actorId != null) {
            event.setActor(userRepository.getReferenceById(actorId));
        }
        event.setAction(action);
        event.setResourceType(resourceType);
        event.setResourceId(resourceId);
        event.setOldValue(oldValue);
        event.setNewValue(newValue);
        auditEventRepository.save(event);
    }
}
