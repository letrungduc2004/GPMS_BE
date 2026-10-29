package com.example.tlu_gpms_system.features.account.mapper;

import com.example.tlu_gpms_system.features.account.dto.response.TeacherResponse;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-10-28T16:12:50+0700",
    comments = "version: 1.6.3, compiler: Eclipse JDT (IDE) 3.46.200.v20261008-1115, environment: Java 25.0.4.1 (Eclipse Adoptium)"
)
@Component
public class TeacherMappingImpl implements TeacherMapping {

    @Override
    public TeacherResponse toResponse(Teacher teacher) {
        if ( teacher == null ) {
            return null;
        }

        TeacherResponse.TeacherResponseBuilder teacherResponse = TeacherResponse.builder();

        teacherResponse.majorName( teacherMajorName( teacher ) );
        teacherResponse.phone( teacherAccountPhone( teacher ) );
        teacherResponse.status( teacherAccountStatus( teacher ) );
        teacherResponse.name( concatTeacherFullName( teacher ) );
        teacherResponse.amount( teacher.getAmount() );
        teacherResponse.organization( teacher.getOrganization() );
        teacherResponse.publicId( teacher.getPublicId() );

        return teacherResponse.build();
    }

    private String teacherMajorName(Teacher teacher) {
        Major major = teacher.getMajor();
        if ( major == null ) {
            return null;
        }
        return major.getName();
    }

    private String teacherAccountPhone(Teacher teacher) {
        Account account = teacher.getAccount();
        if ( account == null ) {
            return null;
        }
        return account.getPhone();
    }

    private Boolean teacherAccountStatus(Teacher teacher) {
        Account account = teacher.getAccount();
        if ( account == null ) {
            return null;
        }
        return account.getStatus();
    }
}
