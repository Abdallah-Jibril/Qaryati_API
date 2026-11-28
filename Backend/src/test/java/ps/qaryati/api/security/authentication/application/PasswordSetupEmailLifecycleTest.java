package ps.qaryati.api.security.authentication.application;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;
import ps.qaryati.api.security.authentication.domain.PasswordResetCode;
import ps.qaryati.api.security.authentication.domain.PasswordSetupEmailJob;
import ps.qaryati.api.security.authentication.domain.PasswordSetupEmailJobStatus;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.PasswordResetCodeRepository;
import ps.qaryati.api.security.authentication.infrastructure.PasswordSetupEmailJobRepository;
import ps.qaryati.api.security.authentication.infrastructure.PasswordSetupEmailSender;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;

import java.time.Instant;
import java.util.Optional;
import java.util.Properties;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PasswordSetupEmailLifecycleTest
{
    private final PasswordSetupEmailJobRepository jobs = mock(PasswordSetupEmailJobRepository.class);
    private final PasswordResetCodeRepository codes = mock(PasswordResetCodeRepository.class);
    private final StaffUserRepository users = mock(StaffUserRepository.class);
    private final PasswordSetupEmailJobClaimService service = new PasswordSetupEmailJobClaimService(jobs, codes, users);
    private final Instant now = Instant.now();
    private final UUID codeId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final UUID jobId = UUID.randomUUID();

    private PasswordSetupEmailJob readyJob()
    {
        PasswordSetupEmailJob job = new PasswordSetupEmailJob(codeId, new byte[]{1, 2}, new byte[]{3, 4}, now.minusSeconds(1));
        ReflectionTestUtils.setField(job, "id", jobId);
        return job;
    }

    @Test
    void claimsReadyJobForExistingUserAndValidCode()
    {
        PasswordSetupEmailJob job = readyJob();
        PasswordResetCode code = new PasswordResetCode(userId, "hash", now.plusSeconds(1200));
        StaffUser user = mock(StaffUser.class);
        when(user.getEmail()).thenReturn("editor@example.com");
        when(jobs.findReadyJob(any())).thenReturn(Optional.of(job));
        when(codes.findById(codeId)).thenReturn(Optional.of(code));
        when(users.findById(userId)).thenReturn(Optional.of(user));

        var claimed = service.claimNext().orElseThrow();
        assertEquals("editor@example.com", claimed.recipientEmail());
        assertEquals(1, claimed.attemptNumber());
        assertEquals(PasswordSetupEmailJobStatus.PROCESSING, job.getStatus());
        byte[] copy = claimed.encryptedCode();
        copy[0] = 99;
        assertEquals(1, claimed.encryptedCode()[0]);
    }

    @Test
    void expiresJobWhenCodeIsExpired()
    {
        PasswordSetupEmailJob job = readyJob();
        when(jobs.findReadyJob(any())).thenReturn(Optional.of(job));
        when(codes.findById(codeId)).thenReturn(Optional.of(new PasswordResetCode(userId, "hash", now.minusSeconds(1))));
        assertTrue(service.claimNext().isEmpty());
        assertEquals(PasswordSetupEmailJobStatus.FAILED, job.getStatus());
        assertNull(job.getEncryptedCode());
        verify(users, never()).findById(any());
    }

    @Test
    void failsJobWhenCodeOrUserDoesNotExist()
    {
        PasswordSetupEmailJob first = readyJob();
        when(jobs.findReadyJob(any())).thenReturn(Optional.of(first));
        assertTrue(service.claimNext().isEmpty());
        assertEquals(PasswordSetupEmailJobStatus.FAILED, first.getStatus());

        PasswordSetupEmailJob second = readyJob();
        when(jobs.findReadyJob(any())).thenReturn(Optional.of(second));
        when(codes.findById(codeId)).thenReturn(Optional.of(new PasswordResetCode(userId, "hash", now.plusSeconds(1200))));
        assertTrue(service.claimNext().isEmpty());
        assertEquals(PasswordSetupEmailJobStatus.FAILED, second.getStatus());
    }

    @Test
    void successfulSendClearsEncryptedCodeAndRejectsStaleAttempt()
    {
        PasswordSetupEmailJob job = readyJob();
        job.claim(now, now.plusSeconds(120));
        when(jobs.findById(jobId)).thenReturn(Optional.of(job));
        service.markSent(jobId, 2);
        assertEquals(PasswordSetupEmailJobStatus.PROCESSING, job.getStatus());
        service.markSent(jobId, 1);
        assertEquals(PasswordSetupEmailJobStatus.SENT, job.getStatus());
        assertNull(job.getEncryptedCode());
        assertNull(job.getEncryptionNonce());
    }

    @Test
    void retryableFailureReschedulesAndPermanentFailureErasesCode()
    {
        PasswordSetupEmailJob job = readyJob();
        job.claim(now, now.plusSeconds(120));
        when(jobs.findById(jobId)).thenReturn(Optional.of(job));
        when(codes.findById(codeId)).thenReturn(Optional.of(new PasswordResetCode(userId, "hash", now.plusSeconds(1200))));
        service.markSendFailure(jobId, 1, true);
        assertEquals(PasswordSetupEmailJobStatus.PENDING, job.getStatus());
        assertEquals(now.plusSeconds(60), job.getNextAttemptAt());
        job.claim(now.plusSeconds(60), now.plusSeconds(180));
        service.markSendFailure(jobId, 2, false);
        assertEquals(PasswordSetupEmailJobStatus.FAILED, job.getStatus());
        assertNull(job.getEncryptedCode());
    }

    @Test
    void senderBuildsVerificationEmailWithoutSendingOtherMessages() throws Exception
    {
        JavaMailSender mail = mock(JavaMailSender.class);
        MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
        when(mail.createMimeMessage()).thenReturn(message);
        PasswordSetupEmailSender sender = new PasswordSetupEmailSender(mail, "sender@example.com");
        sender.sendPasswordSetupCode("editor@example.com", "001234");
        verify(mail).send(message);
        assertEquals("Qaryati | Set or reset your password", message.getSubject());
        assertTrue(message.getContent().toString().contains("001234"));
        assertEquals("editor@example.com", message.getAllRecipients()[0].toString());
    }

    @Test
    void senderRejectsMalformedCodeAndMissingConfiguration()
    {
        JavaMailSender mail = mock(JavaMailSender.class);
        PasswordSetupEmailSender sender = new PasswordSetupEmailSender(mail, "sender@example.com");
        assertThrows(IllegalArgumentException.class, () -> sender.sendPasswordSetupCode("editor@example.com", "123"));
        PasswordSetupEmailSender unconfigured = new PasswordSetupEmailSender(mail, "");
        assertThrows(IllegalStateException.class, () -> unconfigured.sendPasswordSetupCode("editor@example.com", "123456"));
        verifyNoInteractions(mail);
    }

    @Test
    void noPendingJobDoesNotSendAnything()
    {
        assertTrue(service.claimNext().isEmpty());
        verify(codes, never()).findById(any());
        verify(users, never()).findById(any());
    }

    @Test
    void revokedCodeCannotBeSent()
    {
        PasswordSetupEmailJob job = readyJob();
        PasswordResetCode code = new PasswordResetCode(userId, "hash", now.plusSeconds(1200));
        for (int i = 0; i < 5; i++)
        {
            code.recordFailedVerification(now);
        }
        when(jobs.findReadyJob(any())).thenReturn(Optional.of(job));
        when(codes.findById(codeId)).thenReturn(Optional.of(code));
        assertTrue(service.claimNext().isEmpty());
        assertEquals(PasswordSetupEmailJobStatus.FAILED, job.getStatus());
        verify(users, never()).findById(any());
    }

    @Test
    void retryWithoutCodeStopsAndClearsSensitiveData()
    {
        PasswordSetupEmailJob job = readyJob();
        job.claim(now, now.plusSeconds(120));
        when(jobs.findById(jobId)).thenReturn(Optional.of(job));
        service.markSendFailure(jobId, 1, true);
        assertEquals(PasswordSetupEmailJobStatus.FAILED, job.getStatus());
        assertNull(job.getEncryptionNonce());
    }

    @Test
    void jobRejectsEarlyClaimAndExpiredAttempt()
    {
        PasswordSetupEmailJob job = readyJob();
        Instant early = now.minusSeconds(5);
        Instant future = now.plusSeconds(30);
        assertThrows(IllegalStateException.class, () -> job.claim(early, future));
        assertThrows(IllegalArgumentException.class, () -> job.claim(now, now));
        job.claim(now, future);
        assertThrows(IllegalStateException.class, () -> job.markSent(2, now));
        job.markFailed(1);
        assertEquals(PasswordSetupEmailJobStatus.FAILED, job.getStatus());
        assertThrows(IllegalStateException.class, () -> job.claim(now, future));
    }

    @Test
    void encryptedClaimIsImmutableAndComparesByContent()
    {
        var one = new PasswordSetupEmailJobClaimService.ClaimedEmailJob(jobId, 1, "editor@example.com", new byte[]{1}, new byte[]{2}, now, now.plusSeconds(60));
        var same = new PasswordSetupEmailJobClaimService.ClaimedEmailJob(jobId, 1, "editor@example.com", new byte[]{1}, new byte[]{2}, now, now.plusSeconds(60));
        var different = new PasswordSetupEmailJobClaimService.ClaimedEmailJob(jobId, 1, "editor@example.com", new byte[]{3}, new byte[]{2}, now, now.plusSeconds(60));
        assertEquals(one, same);
        assertEquals(one.hashCode(), same.hashCode());
        assertNotEquals(one, different);
        assertFalse(one.toString().contains("editor@example.com"));
        byte[] nonce = one.encryptionNonce();
        nonce[0] = 9;
        assertEquals(2, one.encryptionNonce()[0]);
    }

    @Test
    void encryptedCodeComparesBytesAndKeepsNoncePrivate()
    {
        var one = new PasswordSetupCodeCipher.EncryptedCode(new byte[]{1}, new byte[]{2});
        var same = new PasswordSetupCodeCipher.EncryptedCode(new byte[]{1}, new byte[]{2});
        var different = new PasswordSetupCodeCipher.EncryptedCode(new byte[]{3}, new byte[]{2});
        assertEquals(one, same);
        assertEquals(one.hashCode(), same.hashCode());
        assertNotEquals(one, different);
        byte[] nonce = one.nonce();
        nonce[0] = 9;
        assertEquals(2, one.nonce()[0]);
        assertThrows(IllegalArgumentException.class, () -> new PasswordSetupCodeCipher(new byte[16]));
    }

    @Test
    void workerNeverSendsExpiredCodes()
    {
        PasswordSetupEmailJobClaimService claimService = mock(PasswordSetupEmailJobClaimService.class);
        PasswordSetupEmailSender sender = mock(PasswordSetupEmailSender.class);
        PasswordSetupCodeCipher cipher = new PasswordSetupCodeCipher(new byte[32]);
        var expired = new PasswordSetupEmailJobClaimService.ClaimedEmailJob(jobId, 1, "editor@example.com", new byte[]{1}, new byte[]{2}, now.minusSeconds(1200), now.minusSeconds(1));
        when(claimService.claimNext()).thenReturn(Optional.of(expired));
        new PasswordSetupEmailWorker(claimService, cipher, sender).processNext();
        verify(claimService).markSendFailure(jobId, 1, false);
        verifyNoInteractions(sender);
    }

    @Test
    void workerStopsWhenEncryptedDataCannotBeDecrypted()
    {
        PasswordSetupEmailJobClaimService claimService = mock(PasswordSetupEmailJobClaimService.class);
        PasswordSetupEmailSender sender = mock(PasswordSetupEmailSender.class);
        PasswordSetupCodeCipher cipher = new PasswordSetupCodeCipher(new byte[32]);
        var corrupted = new PasswordSetupEmailJobClaimService.ClaimedEmailJob(jobId, 1, "editor@example.com", new byte[]{1}, new byte[12], now, now.plusSeconds(1200));
        when(claimService.claimNext()).thenReturn(Optional.of(corrupted));
        new PasswordSetupEmailWorker(claimService, cipher, sender).processNext();
        verify(claimService).markSendFailure(jobId, 1, false);
        verifyNoInteractions(sender);
    }
}
