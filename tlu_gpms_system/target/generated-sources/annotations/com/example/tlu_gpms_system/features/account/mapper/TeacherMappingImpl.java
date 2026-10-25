package com.example.tlu_gpms_system.features.account.mapper;

import com.example.tlu_gpms_system.features.account.dto.response.TeacherResponse;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-10-25T21:40:21+0700",
    comments = "version: 1.6.3, compiler: javac, environment: Java 17.0.12 (Oracle Corporation)"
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
        teacherResponse.publicId( teacher.getPublicId() );
        teacherResponse.organization( teacher.getOrganization() );
        teacherResponse.amount( teacher.getAmount() );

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
