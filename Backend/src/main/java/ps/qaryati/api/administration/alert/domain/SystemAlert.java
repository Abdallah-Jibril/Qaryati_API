package ps.qaryati.api.administration.alert.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.shared.domain.BaseEntity;

@Getter
@Entity
@Table(name = "system_alerts")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SystemAlert extends BaseEntity
{
    public enum Type { ACCOUNT_LOCKED, EDITOR_REJECTION_THRESHOLD }

    public enum Status { OPEN, UNDER_REVIEW, CLOSED }

    public enum Severity { MEDIUM, HIGH }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "target_user_id", nullable = false)
    private StaffUser target;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private Type type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Severity severity;

    @Column(name = "trigger_count", nullable = false)
    private int triggerCount;

    public static SystemAlert accountLocked(StaffUser user)
    {
        SystemAlert alert = new SystemAlert();
        alert.target = user;
        alert.type = Type.ACCOUNT_LOCKED;
        alert.status = Status.OPEN;
        alert.severity = Severity.HIGH;
        alert.triggerCount = user.getFailedLoginAttempts();
        return alert;
    }
}
