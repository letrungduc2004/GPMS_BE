package com.example.tlu_gpms_system.features.defense.dto.request;

import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record AssignCouncilMembersRequest(
    @NotEmpty(message = "Danh sách thành viên hội đồng không được để trống")
    @Size(max = 5, message = "Hội đồng tối đa 5 thành viên")
    @Valid List<MemberSlotDto> members
) {
    public record MemberSlotDto(
        @NotNull(message = "ID giảng viên không được để trống")
        Long teacherId,

        @NotNull(message = "Vai trò thành viên không được để trống")
        CouncilMemberRole role
    ) {}
}
