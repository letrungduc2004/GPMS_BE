package com.example.tlu_gpms_system.features.account.mapper;

import com.example.tlu_gpms_system.features.account.dto.response.StudentResponse;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-10-29T00:06:47+0700",
    comments = "version: 1.6.3, compiler: javac, environment: Java 17.0.12 (Oracle Corporation)"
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
        studentResponse.publicId( student.getPublicId() );
        studentResponse.studentCode( student.getStudentCode() );
        studentResponse.className( student.getClassName() );
        studentResponse.status( student.getStatus() );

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
