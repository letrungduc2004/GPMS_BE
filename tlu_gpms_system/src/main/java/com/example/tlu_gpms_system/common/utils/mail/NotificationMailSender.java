package com.example.tlu_gpms_system.common.utils.mail;

import com.example.tlu_gpms_system.features.account.entity.Account;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * Gửi email kèm theo thông báo trong hệ thống (mỗi người nhận một email riêng).
 * <ul>
 *   <li>Đang trong transaction thì chỉ gửi sau khi commit: rollback không gửi mail "ma".</li>
 *   <li>Gửi trên một luồng nền riêng: SMTP chậm không làm chậm request của người dùng.</li>
 *   <li>Gửi lỗi chỉ ghi WARN (không log email người nhận), không ảnh hưởng nghiệp vụ.</li>
 * </ul>
 * Tắt toàn bộ bằng cấu hình {@code gpms.mail.enabled=false}.
 */
@Component
@Slf4j
public class NotificationMailSender {

    private static final String SIGNATURE = """


            Trân trọng,
            Hệ thống Quản lý Đồ án tốt nghiệp (GPMS) - Trường Đại học Thủy Lợi
            (Email gửi tự động, vui lòng không trả lời email này.)""";

    private final MailFuncation mailFuncation;
    private final boolean enabled;
    // Một luồng là đủ: tránh mở nhiều kết nối SMTP cùng lúc và bị giới hạn gửi
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "notification-mail");
        thread.setDaemon(true);
        return thread;
    });

    public NotificationMailSender(MailFuncation mailFuncation,
                                  @Value("${gpms.mail.enabled:true}") boolean enabled) {
        this.mailFuncation = mailFuncation;
        this.enabled = enabled;
    }

    /**
     * Gửi email cho giảng viên: tự thêm lời chào "Kính gửi Thầy/Cô ..." và chữ ký.
     */
    public void sendToTeacher(Account recipient, String title, String body) {
        send(recipient, title, String.format("Kính gửi Thầy/Cô %s,%n%n%s%n%nThầy/Cô vui lòng đăng nhập hệ thống GPMS để xem chi tiết.",
                fullName(recipient), body));
    }

    /**
     * Gửi email cho sinh viên: tự thêm lời chào "Chào bạn ..." và chữ ký.
     */
    public void sendToStudent(Account recipient, String title, String body) {
        send(recipient, title, String.format("Chào bạn %s,%n%n%s%n%nBạn vui lòng đăng nhập hệ thống GPMS để xem chi tiết.",
                fullName(recipient), body));
    }

    /**
     * Gửi email với nội dung đã đầy đủ (đã có lời chào); chỉ thêm chữ ký.
     */
    public void send(Account recipient, String title, String content) {
        if (!enabled || recipient == null || content == null || content.isBlank()) {
            return;
        }
        // Lấy giá trị ngay khi còn trong transaction, luồng nền không đụng tới entity
        String email = recipient.getEmail();
        Long accountId = recipient.getId();
        if (email == null || email.isBlank()) {
            return;
        }
        String fullContent = content + SIGNATURE;
        runAfterCommit(() -> submit(accountId, title, fullContent, email.trim()));
    }

    private void submit(Long accountId, String title, String content, String email) {
        try {
            executor.execute(() -> {
                try {
                    mailFuncation.sendMessage(title, content, email);
                } catch (RuntimeException ex) {
                    log.warn("Gửi email thông báo thất bại (accountId={}): {}", accountId, ex.getMessage());
                }
            });
        } catch (RejectedExecutionException ex) {
            log.warn("Bỏ qua email thông báo do ứng dụng đang tắt (accountId={})", accountId);
        }
    }

    private void runAfterCommit(Runnable task) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            task.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                task.run();
            }
        });
    }

    private static String fullName(Account account) {
        String first = account.getFirstName() != null ? account.getFirstName() : "";
        String last = account.getLastName() != null ? account.getLastName() : "";
        return (first + " " + last).trim();
    }

    @PreDestroy
    void shutdown() {
        executor.shutdown();
    }
}
