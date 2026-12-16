package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AccountQueryService;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilScoreSummaryItemResponse;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilMemberRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilRepository;
import com.example.tlu_gpms_system.features.defense.service.DefenseScoreBoardService;
import com.example.tlu_gpms_system.features.defense.service.DefenseScoreExportService;
import com.example.tlu_gpms_system.features.defense.service.helper.DefenseScoreExcelWriter;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class DefenseScoreExportServiceImpl implements DefenseScoreExportService {

    private static final String VIEWER_ROLES =
            "hasAnyRole('SUPERVISOR', 'LECTURER', 'HEAD_OF_MAJOR', 'CHAIRPERSON', 'SECRETARY', 'COUNCIL_MEMBER', 'EXAMINER', 'COMMENTING_LECTURER', 'ADMIN')";
    private static final String FILE_NAME_PREFIX = "KetQuaDanhGiaTN_";
    private static final Locale VIETNAMESE = Locale.forLanguageTag("vi-VN");
    private static final Pattern YEAR = Pattern.compile("\\d{4}");
    private static final Pattern DIGITS = Pattern.compile("\\d+");

    private final DefenseScoreBoardService defenseScoreBoardService;
    private final DefenseCouncilRepository councilRepository;
    private final DefenseCouncilMemberRepository memberRepository;
    private final AuthenticationService authenticationService;
    private final AccountQueryService accountQueryService;

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize(VIEWER_ROLES)
    public ExportFile exportCouncilScoreBoard(UUID councilPublicId) {
        DefenseCouncil council = councilRepository.findWithDetailsByPublicId(councilPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.COUNCIL_NOT_FOUND));
        // Chỉ Chủ tịch hoặc Thư ký của chính Hội đồng này được xuất file
        requireChairOrSecretary(council);
        // Lấy bảng điểm qua service có sẵn (đủ điểm TB Hội đồng / điểm tổng kết vì người xuất là Chủ tịch / Thư ký)
        List<CouncilScoreSummaryItemResponse> items = defenseScoreBoardService.getCouncilScoreBoards(councilPublicId);

        String code = council.getCode() == null || council.getCode().isBlank() ? "HoiDong" : council.getCode().trim();
        LocalDate signDate = council.getDefenseStartTime() != null
                ? council.getDefenseStartTime().toLocalDate() : LocalDate.now();

        byte[] content = DefenseScoreExcelWriter.write(new DefenseScoreExcelWriter.ExportData(
                code,
                council.getName(),
                council.getMajor() != null ? council.getMajor().getName() : null,
                semesterLabel(council.getSemester()),
                signDate,
                items));
        return new ExportFile(FILE_NAME_PREFIX + code + ".xlsx", content);
    }

    private void requireChairOrSecretary(DefenseCouncil council) {
        Account account = authenticationService.getAccountInfo();
        Teacher teacher = accountQueryService.findTeacherByAccountId(account.getId())
                .orElseThrow(() -> new AppException(ErrorCode.COUNCIL_ROLE_FORBIDDEN));
        CouncilMemberRole role = memberRepository.findByCouncilIdAndTeacherId(council.getId(), teacher.getId())
                .map(DefenseCouncilMember::getRole)
                .orElse(null);
        if (role != CouncilMemberRole.CHAIRPERSON && role != CouncilMemberRole.SECRETARY) {
            throw new AppException(ErrorCode.COUNCIL_ROLE_FORBIDDEN);
        }
    }

    // "HỌC KỲ 2 NĂM HỌC 2024 - 2025" theo dòng tiêu đề của mẫu
    private static String semesterLabel(Semester semester) {
        if (semester == null) {
            return "";
        }
        String term = semester.getTerm() == null ? "" : semester.getTerm().trim();
        String years = academicYears(semester.getAcademicYear());
        if (term.isEmpty() || years == null) {
            String name = semester.getName() == null ? "" : semester.getName().trim();
            return name.toUpperCase(VIETNAMESE);
        }
        String termLabel = DIGITS.matcher(term).matches() ? "HỌC KỲ " + term : term.toUpperCase(VIETNAMESE);
        return termLabel + " NĂM HỌC " + years;
    }

    // "2024-2025" / "2024 - 2025" / "2024" → "2024 - 2025"
    private static String academicYears(String academicYear) {
        if (academicYear == null) {
            return null;
        }
        List<String> years = new ArrayList<>();
        Matcher m = YEAR.matcher(academicYear);
        while (m.find()) {
            years.add(m.group());
        }
        if (years.isEmpty()) {
            return null;
        }
        String end = years.size() > 1 ? years.get(1) : String.valueOf(Integer.parseInt(years.get(0)) + 1);
        return years.get(0) + " - " + end;
    }
}
