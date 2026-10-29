package com.example.tlu_gpms_system.features.semester.mapper;

import com.example.tlu_gpms_system.features.semester.dto.response.SemesterResponse;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-10-28T16:12:50+0700",
    comments = "version: 1.6.3, compiler: Eclipse JDT (IDE) 3.46.200.v20261008-1115, environment: Java 25.0.4.1 (Eclipse Adoptium)"
)
@Component
public class SemesterMappingImpl implements SemesterMapping {

    @Override
    public SemesterResponse toResponse(Semester semester) {
        if ( semester == null ) {
            return null;
        }

        SemesterResponse.SemesterResponseBuilder semesterResponse = SemesterResponse.builder();

        semesterResponse.id( semester.getPublicId() );
        semesterResponse.publicId( semester.getPublicId() );
        semesterResponse.statusCode( mapStatusCode( semester ) );
        semesterResponse.status( mapStatusDescription( semester ) );
        semesterResponse.academicYear( semester.getAcademicYear() );
        semesterResponse.endDate( semester.getEndDate() );
        semesterResponse.name( semester.getName() );
        semesterResponse.startDate( semester.getStartDate() );
        semesterResponse.term( semester.getTerm() );

        return semesterResponse.build();
    }

    @Override
    public List<SemesterResponse> toListResponse(List<Semester> semesters) {
        if ( semesters == null ) {
            return null;
        }

        List<SemesterResponse> list = new ArrayList<SemesterResponse>( semesters.size() );
        for ( Semester semester : semesters ) {
            list.add( toResponse( semester ) );
        }

        return list;
    }
}
