package com.example.tlu_gpms_system.features.defense.service;

import com.example.tlu_gpms_system.features.defense.dto.request.ScheduleDefenseSlotRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilDefenseScheduleResponse;

import java.util.UUID;

/**
 * BƯỚC 13 (Inter 3): Xếp ca bảo vệ cho sinh viên trong Hội đồng.
 */
public interface DefenseScheduleService {

    // Màn Lịch bảo vệ của Hội đồng (thành viên Hội đồng được xem)
    CouncilDefenseScheduleResponse getCouncilDefenseSchedule(UUID councilPublicId);

    // Chủ tịch / Thư ký xếp hoặc sửa ca bảo vệ cho sinh viên
    void scheduleDefenseSlot(UUID defenseAssignmentPublicId, ScheduleDefenseSlotRequest request);

    // Chủ tịch / Thư ký gỡ ca bảo vệ (trả sinh viên về Đủ điều kiện bảo vệ)
    void unscheduleDefenseSlot(UUID defenseAssignmentPublicId);
}
