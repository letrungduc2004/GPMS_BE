package com.example.tlu_gpms_system.features.account.mapper;

import com.example.tlu_gpms_system.features.account.dto.response.StudentResponse;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-10-28T16:12:50+0700",
    comments = "version: 1.6.3, compiler: Eclipse JDT (IDE) 3.46.200.v20261008-1115, environment: Java 25.0.4.1 (Eclipse Adoptium)"
)
@Component
public class StudentMappingImpl implements StudentMapping {

    @Override
    public StudentResponse toResponse(Student student) {
        if ( student == null ) {
            return null;
        }

        StudentResponse.StudentResponseBuilder studentResponse = StudentResponse.builder();

        studentResponse.majorName( studentMajorName( student ) );
        studentResponse.name( concatFullName( student ) );
        studentResponse.className( student.getClassName() );
        studentResponse.publicId( student.getPublicId() );
        studentResponse.status( student.getStatus() );
        studentResponse.studentCode( student.getStudentCode() );

        return studentResponse.build();
    }

    private String studentMajorName(Student student) {
        Major major = student.getMajor();
        if ( major == null ) {
            return null;
        }
        return major.getName();
    }
}
