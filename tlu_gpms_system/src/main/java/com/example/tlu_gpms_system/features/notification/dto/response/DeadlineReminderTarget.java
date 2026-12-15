package com.example.tlu_gpms_system.features.notification.dto.response;

import com.example.tlu_gpms_system.features.account.entity.Account;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/**
 * Projection chỉ đọc cho job nhắc hạn: 1 dòng = 1 đề tài cần nhắc.
 * recipient là người nhận (sinh viên, hoặc giảng viên nhận xét / GVHD chính);
 * các trường còn lại là thông tin sinh viên và đề tài để ghi vào nội dung nhắc.
 * Không qua Jackson nên chỉ cần getter và constructor khớp thứ tự trong SELECT new ...(...).
 */
@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class DeadlineReminderTarget {
    Account recipient;
    String studentCode;
    String studentFirstName;
    String studentLastName;
    String topicName;

    public DeadlineReminderTarget(Account recipient, String studentCode, String studentFirstName,
                                  String studentLastName, String topicName) {
        this.recipient = recipient;
        this.studentCode = studentCode;
        this.studentFirstName = studentFirstName;
        this.studentLastName = studentLastName;
        this.topicName = topicName;
    }
}
