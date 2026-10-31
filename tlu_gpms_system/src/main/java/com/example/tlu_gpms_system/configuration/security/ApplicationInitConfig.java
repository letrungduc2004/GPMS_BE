package com.example.tlu_gpms_system.configuration.security;

import com.example.tlu_gpms_system.features.account.entity.AcademicTitle;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.repository.AcademicTitleRepository;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;

@Component
@RequiredArgsConstructor
public class ApplicationInitConfig implements ApplicationRunner {
    private final AccountRepository accountRepository;
    private final RoleRepository roleRepository;
    private final AcademicTitleRepository academicTitleRepository;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        initAdminAccount();
        initAcademicTitles();
    }

    private void initAdminAccount() {
        String adminEmail = "letrungduc19022004@gmail.com";
        if (!accountRepository.existsByEmail(adminEmail)) {
            List<Role> role = roleRepository.findAllById(List.of(com.example.tlu_gpms_system.common.enums.Role.ADMIN.name()));
            String phone = "031234568";
            if (!accountRepository.findAllByPhoneIn(List.of(phone)).isEmpty()) {
                phone = null;
            }
            Account user = Account.builder()
                    .email(adminEmail)
                    .status(true)
                    .firstName("Ad")
                    .lastName("min")
                    .phone(phone)
                    .roles(new HashSet<>(role))
                    .build();
            accountRepository.save(user);
        }
    }

    private void initAcademicTitles() {
        if (academicTitleRepository.count() == 0) {
            academicTitleRepository.saveAll(List.of(
                    AcademicTitle.builder().code("MASTER").name("Thạc sĩ").abbreviation("ThS.").sortOrder(1).build(),
                    AcademicTitle.builder().code("DOCTOR").name("Tiến sĩ").abbreviation("TS.").sortOrder(2).build(),
                    AcademicTitle.builder().code("ASSOCIATE_PROFESSOR").name("Phó Giáo sư").abbreviation("PGS.TS.").sortOrder(3).build(),
                    AcademicTitle.builder().code("PROFESSOR").name("Giáo sư").abbreviation("GS.TS.").sortOrder(4).build()
            ));
        }
    }
}
