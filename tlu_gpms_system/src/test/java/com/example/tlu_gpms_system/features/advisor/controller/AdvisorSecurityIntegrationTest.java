package com.example.tlu_gpms_system.features.advisor.controller;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashSet;
import java.util.Set;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
public class AdvisorSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuthenticationService authenticationService;

    private String studentToken;
    private String lecturerToken;

    @BeforeEach
    void setUp() {
        Role studentRole = new Role();
        studentRole.setName("STUDENT");

        Account student = Account.builder()
                .id(9901L)
                .email("student_test@tlu.edu.vn")
                .firstName("Sinh")
                .lastName("Vien")
                .phone("0900000001")
                .status(true)
                .roles(new HashSet<>(Set.of(studentRole)))
                .build();
        studentToken = authenticationService.createToken(student);

        Role lecturerRole = new Role();
        lecturerRole.setName("LECTURER");

        Account lecturer = Account.builder()
                .id(9902L)
                .email("lecturer_test@tlu.edu.vn")
                .firstName("Giang")
                .lastName("Vien")
                .phone("0900000002")
                .status(true)
                .roles(new HashSet<>(Set.of(lecturerRole)))
                .build();
        lecturerToken = authenticationService.createToken(lecturer);
    }

    @Test
    @DisplayName("User có vai trò STUDENT gọi API cấu hình GVHD thủ công -> 403 FORBIDDEN (code 2001)")
    void assignAdvisors_manual_studentRole_forbidden() throws Exception {
        String requestJson = """
            {
                "teacherIds": [1, 2],
                "maxStudentsPerTeacher": 10
            }
            """;

        mockMvc.perform(post("/semesters/1/advisors")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andDo(print())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
    }

    @Test
    @DisplayName("User có vai trò LECTURER gọi API cấu hình GVHD thủ công -> 403 FORBIDDEN (code 2001)")
    void assignAdvisors_manual_lecturerRole_forbidden() throws Exception {
        String requestJson = """
            {
                "teacherIds": [1, 2],
                "maxStudentsPerTeacher": 10
            }
            """;

        mockMvc.perform(post("/semesters/1/advisors")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + lecturerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andDo(print())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
    }

    @Test
    @DisplayName("User có vai trò STUDENT gọi API import Excel GVHD -> 403 FORBIDDEN (code 2001)")
    void importAdvisors_excel_studentRole_forbidden() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "test.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "dummy content".getBytes()
        );

        mockMvc.perform(multipart("/semesters/1/advisors/import-excel")
                        .file(file)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andDo(print())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
    }

    @Test
    @DisplayName("User có vai trò LECTURER gọi API import Excel GVHD -> 403 FORBIDDEN (code 2001)")
    void importAdvisors_excel_lecturerRole_forbidden() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "test.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "dummy content".getBytes()
        );

        mockMvc.perform(multipart("/semesters/1/advisors/import-excel")
                        .file(file)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + lecturerToken))
                .andDo(print())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
    }
}
