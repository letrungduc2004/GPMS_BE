package com.example.tlu_gpms_system.features.teamplate.service.impl;

import com.example.tlu_gpms_system.common.dto.PageResponse;
import com.example.tlu_gpms_system.features.teamplate.entity.FileType;
import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryFunction;
import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryUploadResult;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.teamplate.dto.request.TemplateFileCreationRequest;
import com.example.tlu_gpms_system.features.teamplate.dto.request.TemplateFileUpdateRequest;
import com.example.tlu_gpms_system.features.teamplate.dto.response.TemplateFileResponse;
import com.example.tlu_gpms_system.features.teamplate.entity.File;
import com.example.tlu_gpms_system.features.teamplate.mapper.TemplateFileMapping;
import com.example.tlu_gpms_system.features.teamplate.repository.FileRepository;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

/**
 * Unit test TemplateFileServiceImpl: quản lý tài liệu của Trưởng bộ môn trên Cloudinary.
 * Mọi dependency (Repository, Mapper, Cloudinary, AuthenticationService) đều mock.
 */
@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class TemplateFileServiceImplTest {

    private static final String FOLDER = "gpms/templates";
    private static final String DOCX_TYPE =
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document";

    @Mock
    FileRepository fileRepository;
    @Mock
    TemplateFileMapping templateFileMapping;
    @Mock
    CloudinaryFunction cloudinaryFunction;
    @Mock
    AuthenticationService authenticationService;

    @InjectMocks
    TemplateFileServiceImpl templateFileService;

    Account headOfMajor;
    Pageable pageable;

    @BeforeEach
    void setUp() {
        headOfMajor = Account.builder()
                .id(1L)
                .email("tbm@tlu.edu.vn")
                .firstName("Nguyễn Văn")
                .lastName("An")
                .status(true)
                .build();
        pageable = PageRequest.of(0, 10);
    }

    // ===== Dữ liệu dùng chung =====

    private MockMultipartFile docFile(String originalName) {
        return new MockMultipartFile("file", originalName, DOCX_TYPE,
                "noi dung tai lieu".getBytes(StandardCharsets.UTF_8));
    }

    private File existingFile(UUID publicId) {
        return File.builder()
                .id(10L)
                .publicId(publicId)
                .fileName("Mẫu đề cương cũ")
                .fileUrl("https://res.cloudinary.com/demo/raw/upload/gpms/templates/old.docx")
                .publicValue("gpms/templates/old.docx")
                .fileSize(1024L)
                .fileType(FileType.TEMPLATE)
                .uploadedBy(headOfMajor)
                .build();
    }

    // ===== getAll =====

    @Test
    @UnitTestCase(id = "UTC366", method = "getAll", type = UnitTestCase.Type.NORMAL,
            precondition = "fileRepository.search(\"mẫu\", TEMPLATE, pageable) trả về 1 tài liệu; "
                    + "templateFileMapping.toResponse trả về response tương ứng",
            input = "keyword = \"  mẫu  \"; fileType = TEMPLATE; pageable = {page: 0, size: 10}",
            returns = "PageResponse {totalElements: 1, content: [tài liệu \"Mẫu đề cương K66\"]}; "
                    + "keyword được trim thành \"mẫu\" trước khi tìm")
    void UTC366_getAll_keywordWithSpaces_returnTrimmedSearchResult() {
        File file = existingFile(UUID.randomUUID());
        TemplateFileResponse response = TemplateFileResponse.builder()
                .publicId(file.getPublicId())
                .fileName("Mẫu đề cương K66")
                .fileType(FileType.TEMPLATE)
                .build();
        when(fileRepository.search("mẫu", FileType.TEMPLATE, pageable))
                .thenReturn(new PageImpl<>(List.of(file), pageable, 1));
        when(templateFileMapping.toResponse(file)).thenReturn(response);

        PageResponse<TemplateFileResponse> result =
                templateFileService.getAll("  mẫu  ", FileType.TEMPLATE, pageable);

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).containsExactly(response);
        verify(fileRepository).search("mẫu", FileType.TEMPLATE, pageable);
    }

    @Test
    @UnitTestCase(id = "UTC367", method = "getAll", type = UnitTestCase.Type.BOUNDARY,
            precondition = "fileRepository.search(null, null, pageable) trả về trang rỗng",
            input = "keyword = \"   \"; fileType = null; pageable = {page: 0, size: 10}",
            returns = "PageResponse {totalElements: 0, content: []}; keyword toàn khoảng trắng được coi là null; "
                    + "không gọi templateFileMapping.toResponse")
    void UTC367_getAll_blankKeyword_returnEmptyPage() {
        Page<File> empty = new PageImpl<>(List.of(), pageable, 0);
        when(fileRepository.search(null, null, pageable)).thenReturn(empty);

        PageResponse<TemplateFileResponse> result = templateFileService.getAll("   ", null, pageable);

        assertThat(result.getTotalElements()).isZero();
        assertThat(result.getContent()).isEmpty();
        verify(fileRepository).search(null, null, pageable);
        verify(templateFileMapping, never()).toResponse(any());
    }

    // ===== getVisibleTemplates =====

    @Test
    @UnitTestCase(id = "UTC383", method = "getVisibleTemplates", type = UnitTestCase.Type.NORMAL,
            precondition = "fileRepository.searchInTypes(\"mẫu\", null, {OUTLINE, FINAL_REPORT, DEFENSE_PRESENTATION}, pageable) "
                    + "trả về 1 tài liệu loại OUTLINE",
            input = "keyword = \"  mẫu  \"; fileType = null; pageable = {page: 0, size: 10}",
            returns = "PageResponse {totalElements: 1, content: [tài liệu \"Mẫu đề cương K66\"]}; "
                    + "keyword được trim; truy vấn chỉ lấy đúng 3 loại OUTLINE, FINAL_REPORT, DEFENSE_PRESENTATION")
    void UTC383_getVisibleTemplates_keywordWithSpaces_onlySharedTypes() {
        File file = existingFile(UUID.randomUUID());
        file.setFileType(FileType.OUTLINE);
        TemplateFileResponse response = TemplateFileResponse.builder()
                .publicId(file.getPublicId())
                .fileName("Mẫu đề cương K66")
                .fileType(FileType.OUTLINE)
                .build();
        when(fileRepository.searchInTypes(eq("mẫu"), isNull(), anyCollection(), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(file), pageable, 1));
        when(templateFileMapping.toResponse(file)).thenReturn(response);

        PageResponse<TemplateFileResponse> result =
                templateFileService.getVisibleTemplates("  mẫu  ", null, pageable);

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).containsExactly(response);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<FileType>> typesCaptor = ArgumentCaptor.forClass(Collection.class);
        verify(fileRepository).searchInTypes(eq("mẫu"), isNull(), typesCaptor.capture(), eq(pageable));
        assertThat(typesCaptor.getValue()).containsExactlyInAnyOrder(
                FileType.OUTLINE, FileType.FINAL_REPORT, FileType.DEFENSE_PRESENTATION);
        verify(fileRepository, never()).search(any(), any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC384", method = "getVisibleTemplates", type = UnitTestCase.Type.ABNORMAL,
            input = "keyword = null; fileType = ATTACHMENT; pageable = {page: 0, size: 10}",
            returns = "PageResponse {totalElements: 0, content: []}; không truy vấn DB")
    void UTC384_getVisibleTemplates_hiddenTypeAttachment_returnEmptyWithoutQuery() {
        PageResponse<TemplateFileResponse> result =
                templateFileService.getVisibleTemplates(null, FileType.ATTACHMENT, pageable);

        assertThat(result.getTotalElements()).isZero();
        assertThat(result.getContent()).isEmpty();
        verifyNoInteractions(fileRepository, templateFileMapping);
    }

    @Test
    @UnitTestCase(id = "UTC385", method = "getVisibleTemplates", type = UnitTestCase.Type.ABNORMAL,
            input = "keyword = \"mẫu\"; fileType = TEMPLATE; pageable = {page: 0, size: 10}",
            returns = "PageResponse {totalElements: 0, content: []}; không truy vấn DB")
    void UTC385_getVisibleTemplates_hiddenTypeTemplate_returnEmptyWithoutQuery() {
        PageResponse<TemplateFileResponse> result =
                templateFileService.getVisibleTemplates("mẫu", FileType.TEMPLATE, pageable);

        assertThat(result.getTotalElements()).isZero();
        assertThat(result.getContent()).isEmpty();
        verifyNoInteractions(fileRepository, templateFileMapping);
    }

    @Test
    @UnitTestCase(id = "UTC386", method = "getVisibleTemplates", type = UnitTestCase.Type.BOUNDARY,
            precondition = "fileRepository.searchInTypes(null, null, {OUTLINE, FINAL_REPORT, DEFENSE_PRESENTATION}, pageable) trả về trang rỗng",
            input = "keyword = \"   \"; fileType = null; pageable = {page: 0, size: 10}",
            returns = "PageResponse {totalElements: 0, content: []}; keyword toàn khoảng trắng được coi là null; "
                    + "không gọi templateFileMapping.toResponse")
    void UTC386_getVisibleTemplates_blankKeyword_returnEmptyPage() {
        when(fileRepository.searchInTypes(isNull(), isNull(), anyCollection(), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        PageResponse<TemplateFileResponse> result =
                templateFileService.getVisibleTemplates("   ", null, pageable);

        assertThat(result.getTotalElements()).isZero();
        assertThat(result.getContent()).isEmpty();
        verify(fileRepository).searchInTypes(isNull(), isNull(), anyCollection(), eq(pageable));
        verify(templateFileMapping, never()).toResponse(any());
    }

    // ===== create =====

    @Test
    @UnitTestCase(id = "UTC368", method = "create", type = UnitTestCase.Type.NORMAL,
            precondition = "authenticationService.getAccountInfo trả về tài khoản TBM; "
                    + "cloudinaryFunction.uploadFile trả về {url, publicId: \"gpms/templates/abc_Mau_de_cuong.docx\", bytes: 2048}",
            input = "file = Mau_de_cuong.docx (17 bytes); request = {fileName: null, fileType: TEMPLATE}",
            returns = "void; upload vào thư mục \"gpms/templates\"; gọi fileRepository.saveAndFlush 1 lần với "
                    + "{fileName: \"Mau_de_cuong.docx\", fileUrl, publicValue, fileSize: 2048, fileType: TEMPLATE, uploadedBy: TBM}")
    void UTC368_create_validDocxWithoutName_saveWithOriginalName() {
        MockMultipartFile file = docFile("Mau_de_cuong.docx");
        TemplateFileCreationRequest request = TemplateFileCreationRequest.builder()
                .fileType(FileType.TEMPLATE)
                .build();
        CloudinaryUploadResult uploaded = new CloudinaryUploadResult(
                "https://res.cloudinary.com/demo/raw/upload/gpms/templates/abc_Mau_de_cuong.docx",
                "gpms/templates/abc_Mau_de_cuong.docx", 2048L);
        when(authenticationService.getAccountInfo()).thenReturn(headOfMajor);
        when(cloudinaryFunction.uploadFile(file, FOLDER)).thenReturn(uploaded);

        templateFileService.create(file, request);

        ArgumentCaptor<File> captor = ArgumentCaptor.forClass(File.class);
        verify(fileRepository, times(1)).saveAndFlush(captor.capture());
        File saved = captor.getValue();
        assertThat(saved.getFileName()).isEqualTo("Mau_de_cuong.docx");
        assertThat(saved.getFileUrl()).isEqualTo(uploaded.url());
        assertThat(saved.getPublicValue()).isEqualTo(uploaded.publicId());
        assertThat(saved.getFileSize()).isEqualTo(2048L);
        assertThat(saved.getFileType()).isEqualTo(FileType.TEMPLATE);
        assertThat(saved.getUploadedBy()).isSameAs(headOfMajor);
        assertThat(saved.getPublicId()).isNotNull();
        verify(cloudinaryFunction, never()).deleteFile(anyString());
    }

    @Test
    @UnitTestCase(id = "UTC369", method = "create", type = UnitTestCase.Type.NORMAL,
            precondition = "authenticationService.getAccountInfo trả về tài khoản TBM; cloudinaryFunction.uploadFile thành công",
            input = "file = Mau_de_cuong.docx; request = {fileName: \"  Mẫu đề cương K66  \", fileType: OUTLINE}",
            returns = "void; gọi fileRepository.saveAndFlush với {fileName: \"Mẫu đề cương K66\" (đã trim), fileType: OUTLINE}")
    void UTC369_create_customName_saveTrimmedName() {
        MockMultipartFile file = docFile("Mau_de_cuong.docx");
        TemplateFileCreationRequest request = TemplateFileCreationRequest.builder()
                .fileName("  Mẫu đề cương K66  ")
                .fileType(FileType.OUTLINE)
                .build();
        when(authenticationService.getAccountInfo()).thenReturn(headOfMajor);
        when(cloudinaryFunction.uploadFile(file, FOLDER)).thenReturn(
                new CloudinaryUploadResult("https://cdn/x.docx", "gpms/templates/x.docx", 17L));

        templateFileService.create(file, request);

        ArgumentCaptor<File> captor = ArgumentCaptor.forClass(File.class);
        verify(fileRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getFileName()).isEqualTo("Mẫu đề cương K66");
        assertThat(captor.getValue().getFileType()).isEqualTo(FileType.OUTLINE);
    }

    @Test
    @UnitTestCase(id = "UTC370", method = "create", type = UnitTestCase.Type.ABNORMAL,
            input = "file = Mau_de_cuong.docx (0 bytes); request = {fileType: TEMPLATE}",
            exception = "AppException: TEMPLATE_FILE_EMPTY (\"Vui lòng chọn tài liệu cần tải lên\")",
            returns = "Không upload Cloudinary, không lưu DB")
    void UTC370_create_emptyFile_throwAppException() {
        MockMultipartFile file = new MockMultipartFile("file", "Mau_de_cuong.docx", DOCX_TYPE, new byte[0]);
        TemplateFileCreationRequest request = TemplateFileCreationRequest.builder()
                .fileType(FileType.TEMPLATE)
                .build();

        assertThatThrownBy(() -> templateFileService.create(file, request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TEMPLATE_FILE_EMPTY);
        verify(cloudinaryFunction, never()).uploadFile(any(), anyString());
        verify(fileRepository, never()).saveAndFlush(any());
    }

    @Test
    @UnitTestCase(id = "UTC371", method = "create", type = UnitTestCase.Type.ABNORMAL,
            input = "file = virus.exe; request = {fileType: TEMPLATE}",
            exception = "AppException: TEMPLATE_FILE_EXTENSION_INVALID (\"Định dạng tài liệu không được hỗ trợ "
                    + "(chỉ nhận PDF, DOC, DOCX, XLS, XLSX, PPT, PPTX, TXT, ZIP, RAR)\")",
            returns = "Không upload Cloudinary, không lưu DB")
    void UTC371_create_exeExtension_throwAppException() {
        MockMultipartFile file = new MockMultipartFile("file", "virus.exe",
                "application/octet-stream", new byte[]{1, 2, 3});
        TemplateFileCreationRequest request = TemplateFileCreationRequest.builder()
                .fileType(FileType.TEMPLATE)
                .build();

        assertThatThrownBy(() -> templateFileService.create(file, request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TEMPLATE_FILE_EXTENSION_INVALID);
        verify(cloudinaryFunction, never()).uploadFile(any(), anyString());
        verify(fileRepository, never()).saveAndFlush(any());
    }

    @Test
    @UnitTestCase(id = "UTC372", method = "create", type = UnitTestCase.Type.ABNORMAL,
            input = "file = README (không có đuôi); request = {fileType: TEMPLATE}",
            exception = "AppException: TEMPLATE_FILE_EXTENSION_INVALID (\"Định dạng tài liệu không được hỗ trợ "
                    + "(chỉ nhận PDF, DOC, DOCX, XLS, XLSX, PPT, PPTX, TXT, ZIP, RAR)\")",
            returns = "Không upload Cloudinary, không lưu DB")
    void UTC372_create_noExtension_throwAppException() {
        MockMultipartFile file = new MockMultipartFile("file", "README",
                "text/plain", "hello".getBytes(StandardCharsets.UTF_8));
        TemplateFileCreationRequest request = TemplateFileCreationRequest.builder()
                .fileType(FileType.TEMPLATE)
                .build();

        assertThatThrownBy(() -> templateFileService.create(file, request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TEMPLATE_FILE_EXTENSION_INVALID);
        verify(cloudinaryFunction, never()).uploadFile(any(), anyString());
        verify(fileRepository, never()).saveAndFlush(any());
    }

    @Test
    @UnitTestCase(id = "UTC373", method = "create", type = UnitTestCase.Type.BOUNDARY,
            precondition = "authenticationService.getAccountInfo trả về tài khoản TBM; cloudinaryFunction.uploadFile thành công",
            input = "file = BAO_CAO.PDF (đuôi viết hoa); request = {fileType: FINAL_REPORT}",
            returns = "void; đuôi .PDF được chấp nhận (không phân biệt hoa thường); upload và gọi fileRepository.saveAndFlush 1 lần")
    void UTC373_create_upperCaseExtension_accepted() {
        MockMultipartFile file = new MockMultipartFile("file", "BAO_CAO.PDF",
                "application/pdf", "%PDF-1.7".getBytes(StandardCharsets.UTF_8));
        TemplateFileCreationRequest request = TemplateFileCreationRequest.builder()
                .fileType(FileType.FINAL_REPORT)
                .build();
        when(authenticationService.getAccountInfo()).thenReturn(headOfMajor);
        when(cloudinaryFunction.uploadFile(file, FOLDER)).thenReturn(
                new CloudinaryUploadResult("https://cdn/BAO_CAO.pdf", "gpms/templates/abc_BAO_CAO.pdf", 8L));

        templateFileService.create(file, request);

        verify(cloudinaryFunction).uploadFile(file, FOLDER);
        ArgumentCaptor<File> captor = ArgumentCaptor.forClass(File.class);
        verify(fileRepository, times(1)).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getFileName()).isEqualTo("BAO_CAO.PDF");
    }

    @Test
    @UnitTestCase(id = "UTC374", method = "create", type = UnitTestCase.Type.BOUNDARY,
            precondition = "authenticationService.getAccountInfo trả về tài khoản TBM; cloudinaryFunction.uploadFile thành công",
            input = "file = <296 ký tự 'a'>.pdf (tên gốc 300 ký tự); request = {fileName: null, fileType: TEMPLATE}",
            returns = "void; tên lưu DB bị cắt còn đúng 255 ký tự đầu của tên gốc")
    void UTC374_create_originalNameOver255_truncateTo255() {
        String longName = "a".repeat(296) + ".pdf";
        MockMultipartFile file = new MockMultipartFile("file", longName,
                "application/pdf", "%PDF-1.7".getBytes(StandardCharsets.UTF_8));
        TemplateFileCreationRequest request = TemplateFileCreationRequest.builder()
                .fileType(FileType.TEMPLATE)
                .build();
        when(authenticationService.getAccountInfo()).thenReturn(headOfMajor);
        when(cloudinaryFunction.uploadFile(file, FOLDER)).thenReturn(
                new CloudinaryUploadResult("https://cdn/long.pdf", "gpms/templates/long.pdf", 8L));

        templateFileService.create(file, request);

        ArgumentCaptor<File> captor = ArgumentCaptor.forClass(File.class);
        verify(fileRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getFileName())
                .hasSize(255)
                .isEqualTo(longName.substring(0, 255));
    }

    @Test
    @UnitTestCase(id = "UTC375", method = "create", type = UnitTestCase.Type.ABNORMAL,
            precondition = "cloudinaryFunction.uploadFile thành công với publicId \"gpms/templates/abc_Mau.docx\"; "
                    + "fileRepository.saveAndFlush ném RuntimeException (lỗi DB)",
            input = "file = Mau.docx; request = {fileType: TEMPLATE}",
            exception = "RuntimeException (lỗi DB) được ném lại nguyên vẹn cho caller",
            returns = "Gọi cloudinaryFunction.deleteFile(\"gpms/templates/abc_Mau.docx\") 1 lần để dọn file vừa upload")
    void UTC375_create_saveFailed_rollbackUploadAndRethrow() {
        MockMultipartFile file = docFile("Mau.docx");
        TemplateFileCreationRequest request = TemplateFileCreationRequest.builder()
                .fileType(FileType.TEMPLATE)
                .build();
        RuntimeException dbError = new RuntimeException("Lỗi kết nối DB");
        when(authenticationService.getAccountInfo()).thenReturn(headOfMajor);
        when(cloudinaryFunction.uploadFile(file, FOLDER)).thenReturn(
                new CloudinaryUploadResult("https://cdn/abc_Mau.docx", "gpms/templates/abc_Mau.docx", 17L));
        when(fileRepository.saveAndFlush(any(File.class))).thenThrow(dbError);
        when(cloudinaryFunction.deleteFile("gpms/templates/abc_Mau.docx")).thenReturn(true);

        assertThatThrownBy(() -> templateFileService.create(file, request))
                .isSameAs(dbError);
        verify(cloudinaryFunction, times(1)).deleteFile("gpms/templates/abc_Mau.docx");
    }

    // ===== update =====

    @Test
    @UnitTestCase(id = "UTC376", method = "update", type = UnitTestCase.Type.ABNORMAL,
            precondition = "fileRepository.findByPublicId trả về Optional.empty()",
            input = "publicId = <uuid không tồn tại>; file = null; request = {fileName: \"Tên mới\"}",
            exception = "AppException: TEMPLATE_FILE_NOT_FOUND (\"Không tìm thấy tài liệu\")",
            returns = "Không lưu DB, không upload")
    void UTC376_update_notFound_throwAppException() {
        UUID publicId = UUID.randomUUID();
        TemplateFileUpdateRequest request = TemplateFileUpdateRequest.builder()
                .fileName("Tên mới")
                .build();
        when(fileRepository.findByPublicId(publicId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> templateFileService.update(publicId, null, request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TEMPLATE_FILE_NOT_FOUND);
        verify(fileRepository, never()).save(any());
        verify(fileRepository, never()).saveAndFlush(any());
        verify(cloudinaryFunction, never()).uploadFile(any(), anyString());
    }

    @Test
    @UnitTestCase(id = "UTC377", method = "update", type = UnitTestCase.Type.NORMAL,
            precondition = "fileRepository.findByPublicId trả về tài liệu {fileName: \"Mẫu đề cương cũ\", fileType: TEMPLATE, fileUrl: old.docx}",
            input = "publicId = <uuid tài liệu>; file = null; request = {fileName: \"  Phiếu nhận xét GVHD  \", fileType: REVIEW_FORM}",
            returns = "void; gọi fileRepository.save 1 lần với {fileName: \"Phiếu nhận xét GVHD\", fileType: REVIEW_FORM}; "
                    + "fileUrl, publicValue, fileSize giữ nguyên; không gọi uploadFile")
    void UTC377_update_renameAndChangeTypeWithoutFile_saveWithoutUpload() {
        UUID publicId = UUID.randomUUID();
        File entity = existingFile(publicId);
        TemplateFileUpdateRequest request = TemplateFileUpdateRequest.builder()
                .fileName("  Phiếu nhận xét GVHD  ")
                .fileType(FileType.REVIEW_FORM)
                .build();
        when(fileRepository.findByPublicId(publicId)).thenReturn(Optional.of(entity));

        templateFileService.update(publicId, null, request);

        ArgumentCaptor<File> captor = ArgumentCaptor.forClass(File.class);
        verify(fileRepository, times(1)).save(captor.capture());
        File saved = captor.getValue();
        assertThat(saved.getFileName()).isEqualTo("Phiếu nhận xét GVHD");
        assertThat(saved.getFileType()).isEqualTo(FileType.REVIEW_FORM);
        assertThat(saved.getFileUrl())
                .isEqualTo("https://res.cloudinary.com/demo/raw/upload/gpms/templates/old.docx");
        assertThat(saved.getPublicValue()).isEqualTo("gpms/templates/old.docx");
        assertThat(saved.getFileSize()).isEqualTo(1024L);
        verify(cloudinaryFunction, never()).uploadFile(any(), anyString());
        verify(fileRepository, never()).saveAndFlush(any());
    }

    @Test
    @UnitTestCase(id = "UTC378", method = "update", type = UnitTestCase.Type.NORMAL,
            precondition = "fileRepository.findByPublicId trả về tài liệu cũ (old.docx, 1024 bytes); "
                    + "cloudinaryFunction.uploadFile trả về {publicId: \"gpms/templates/new_Huong_dan.pdf\", bytes: 4096}; "
                    + "authenticationService.getAccountInfo trả về tài khoản TBM",
            input = "publicId = <uuid tài liệu>; file = Huong_dan_2026.pdf; request = {fileName: null, fileType: null}",
            returns = "void; gọi fileRepository.saveAndFlush với {fileName: \"Huong_dan_2026.pdf\", fileUrl mới, "
                    + "publicValue: \"gpms/templates/new_Huong_dan.pdf\", fileSize: 4096, fileType: TEMPLATE (giữ nguyên)}; "
                    + "không gọi deleteFile (giữ file cũ trên Cloudinary)")
    void UTC378_update_newFileWithoutName_replaceFileKeepOldOnCloudinary() {
        UUID publicId = UUID.randomUUID();
        File entity = existingFile(publicId);
        MockMultipartFile file = new MockMultipartFile("file", "Huong_dan_2026.pdf",
                "application/pdf", "%PDF-1.7".getBytes(StandardCharsets.UTF_8));
        TemplateFileUpdateRequest request = new TemplateFileUpdateRequest();
        CloudinaryUploadResult uploaded = new CloudinaryUploadResult(
                "https://res.cloudinary.com/demo/raw/upload/gpms/templates/new_Huong_dan.pdf",
                "gpms/templates/new_Huong_dan.pdf", 4096L);
        when(fileRepository.findByPublicId(publicId)).thenReturn(Optional.of(entity));
        when(cloudinaryFunction.uploadFile(file, FOLDER)).thenReturn(uploaded);
        when(authenticationService.getAccountInfo()).thenReturn(headOfMajor);

        templateFileService.update(publicId, file, request);

        ArgumentCaptor<File> captor = ArgumentCaptor.forClass(File.class);
        verify(fileRepository, times(1)).saveAndFlush(captor.capture());
        File saved = captor.getValue();
        assertThat(saved.getFileName()).isEqualTo("Huong_dan_2026.pdf");
        assertThat(saved.getFileUrl()).isEqualTo(uploaded.url());
        assertThat(saved.getPublicValue()).isEqualTo(uploaded.publicId());
        assertThat(saved.getFileSize()).isEqualTo(4096L);
        assertThat(saved.getFileType()).isEqualTo(FileType.TEMPLATE);
        assertThat(saved.getUploadedBy()).isSameAs(headOfMajor);
        verify(cloudinaryFunction, never()).deleteFile(anyString());
        verify(fileRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC379", method = "update", type = UnitTestCase.Type.ABNORMAL,
            precondition = "fileRepository.findByPublicId trả về tài liệu {fileName: \"Mẫu đề cương cũ\", fileType: TEMPLATE}",
            input = "publicId = <uuid tài liệu>; file = virus.exe; request = {fileName: \"Tên mới\", fileType: OTHER}",
            exception = "AppException: TEMPLATE_FILE_EXTENSION_INVALID (\"Định dạng tài liệu không được hỗ trợ "
                    + "(chỉ nhận PDF, DOC, DOCX, XLS, XLSX, PPT, PPTX, TXT, ZIP, RAR)\")",
            returns = "Không upload, không lưu DB; tên và loại tài liệu không bị thay đổi")
    void UTC379_update_invalidNewFile_throwAppExceptionAndKeepEntity() {
        UUID publicId = UUID.randomUUID();
        File entity = existingFile(publicId);
        MockMultipartFile file = new MockMultipartFile("file", "virus.exe",
                "application/octet-stream", new byte[]{1, 2, 3});
        TemplateFileUpdateRequest request = TemplateFileUpdateRequest.builder()
                .fileName("Tên mới")
                .fileType(FileType.OTHER)
                .build();
        when(fileRepository.findByPublicId(publicId)).thenReturn(Optional.of(entity));

        assertThatThrownBy(() -> templateFileService.update(publicId, file, request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TEMPLATE_FILE_EXTENSION_INVALID);
        assertThat(entity.getFileName()).isEqualTo("Mẫu đề cương cũ");
        assertThat(entity.getFileType()).isEqualTo(FileType.TEMPLATE);
        verify(cloudinaryFunction, never()).uploadFile(any(), anyString());
        verify(fileRepository, never()).save(any());
        verify(fileRepository, never()).saveAndFlush(any());
    }

    @Test
    @UnitTestCase(id = "UTC380", method = "update", type = UnitTestCase.Type.BOUNDARY,
            precondition = "fileRepository.findByPublicId trả về tài liệu {fileName: \"Mẫu đề cương cũ\", fileType: TEMPLATE}",
            input = "publicId = <uuid tài liệu>; file = null; request = {fileName: \"   \", fileType: null}",
            returns = "void; gọi fileRepository.save 1 lần, tên \"Mẫu đề cương cũ\" và loại TEMPLATE giữ nguyên; không upload")
    void UTC380_update_blankNameAndNullType_keepOldValues() {
        UUID publicId = UUID.randomUUID();
        File entity = existingFile(publicId);
        TemplateFileUpdateRequest request = TemplateFileUpdateRequest.builder()
                .fileName("   ")
                .build();
        when(fileRepository.findByPublicId(publicId)).thenReturn(Optional.of(entity));

        templateFileService.update(publicId, null, request);

        ArgumentCaptor<File> captor = ArgumentCaptor.forClass(File.class);
        verify(fileRepository, times(1)).save(captor.capture());
        assertThat(captor.getValue().getFileName()).isEqualTo("Mẫu đề cương cũ");
        assertThat(captor.getValue().getFileType()).isEqualTo(FileType.TEMPLATE);
        verify(cloudinaryFunction, never()).uploadFile(any(), anyString());
    }

    // ===== delete =====

    @Test
    @UnitTestCase(id = "UTC381", method = "delete", type = UnitTestCase.Type.NORMAL,
            precondition = "fileRepository.findByPublicId trả về tài liệu đang tồn tại",
            input = "publicId = <uuid tài liệu>",
            returns = "void; gọi fileRepository.delete 1 lần với đúng tài liệu; không gọi cloudinaryFunction (giữ file trên Cloudinary)")
    void UTC381_delete_found_deleteDbRecordOnly() {
        UUID publicId = UUID.randomUUID();
        File entity = existingFile(publicId);
        when(fileRepository.findByPublicId(publicId)).thenReturn(Optional.of(entity));

        templateFileService.delete(publicId);

        verify(fileRepository, times(1)).delete(entity);
        verifyNoInteractions(cloudinaryFunction);
    }

    @Test
    @UnitTestCase(id = "UTC382", method = "delete", type = UnitTestCase.Type.ABNORMAL,
            precondition = "fileRepository.findByPublicId trả về Optional.empty()",
            input = "publicId = <uuid không tồn tại>",
            exception = "AppException: TEMPLATE_FILE_NOT_FOUND (\"Không tìm thấy tài liệu\")",
            returns = "Không gọi fileRepository.delete")
    void UTC382_delete_notFound_throwAppException() {
        UUID publicId = UUID.randomUUID();
        when(fileRepository.findByPublicId(publicId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> templateFileService.delete(publicId))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TEMPLATE_FILE_NOT_FOUND);
        verify(fileRepository, never()).delete(any());
        verifyNoInteractions(cloudinaryFunction);
    }
}
