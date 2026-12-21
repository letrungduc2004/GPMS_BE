package com.example.tlu_gpms_system.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Đồng hồ hệ thống dùng chung, inject vào service cần so sánh với giờ hiện tại.
 * Dùng Clock thay vì gọi thẳng LocalDateTime.now() để unit test cố định được thời điểm "bây giờ".
 * Múi giờ theo JVM (container đặt TZ=Asia/Ho_Chi_Minh).
 */
@Configuration
public class ClockConfiguration {

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
