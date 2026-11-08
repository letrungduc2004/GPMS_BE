
package com.example.tlu_gpms_system.features.semester.service;

import com.example.tlu_gpms_system.features.semester.entity.Deadline;
import com.example.tlu_gpms_system.features.semester.entity.DeadlineType;

import java.util.List;

public interface DeadlineService {

    // Lấy danh sách deadline theo học kỳ và loại deadline.
    // Dùng nội bộ cho các Feature khác.
    List<Deadline> getBySemesterIdAndType(Long semesterId, DeadlineType type);
}
