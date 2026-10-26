package com.example.tlu_gpms_system.features.faculty.mapper;

import com.example.tlu_gpms_system.features.faculty.dto.request.FacultyCreationRequest;
import com.example.tlu_gpms_system.features.faculty.dto.request.FacultyUpdateRequest;
import com.example.tlu_gpms_system.features.faculty.dto.response.FacultyDetailResponse;
import com.example.tlu_gpms_system.features.faculty.dto.response.FacultyResponse;
import com.example.tlu_gpms_system.features.faculty.entity.Faculty;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-10-26T17:29:55+0700",
    comments = "version: 1.6.3, compiler: javac, environment: Java 17.0.12 (Oracle Corporation)"
)
@Component
public class FacultyMappingImpl implements FacultyMapping {

    @Override
    public Faculty toEntity(FacultyCreationRequest request) {
        if ( request == null ) {
            return null;
        }

        Faculty.FacultyBuilder faculty = Faculty.builder();

        faculty.code( request.getCode() );
        faculty.name( request.getName() );
        faculty.description( request.getDescription() );
        faculty.status( request.getStatus() );

        return faculty.build();
    }

    @Override
    public void toUpdate(Faculty entity, FacultyUpdateRequest request) {
        if ( request == null ) {
            return;
        }

        if ( request.getCode() != null ) {
            entity.setCode( request.getCode() );
        }
        if ( request.getName() != null ) {
            entity.setName( request.getName() );
        }
        if ( request.getDescription() != null ) {
            entity.setDescription( request.getDescription() );
        }
        if ( request.getStatus() != null ) {
            entity.setStatus( request.getStatus() );
        }
    }

    @Override
    public FacultyResponse toResponse(Faculty faculty) {
        if ( faculty == null ) {
            return null;
        }

        FacultyResponse.FacultyResponseBuilder facultyResponse = FacultyResponse.builder();

        facultyResponse.id( faculty.getPublicId() );
        facultyResponse.publicId( faculty.getPublicId() );
        facultyResponse.status( mapFacultyStatusDescription( faculty ) );
        facultyResponse.statusCode( faculty.getStatus() );
        facultyResponse.code( faculty.getCode() );
        facultyResponse.name( faculty.getName() );

        return facultyResponse.build();
    }

    @Override
    public FacultyDetailResponse toDetailResponse(Faculty faculty) {
        if ( faculty == null ) {
            return null;
        }

        FacultyDetailResponse.FacultyDetailResponseBuilder facultyDetailResponse = FacultyDetailResponse.builder();

        facultyDetailResponse.id( faculty.getPublicId() );
        facultyDetailResponse.publicId( faculty.getPublicId() );
        facultyDetailResponse.status( mapFacultyStatusDescription( faculty ) );
        facultyDetailResponse.statusCode( faculty.getStatus() );
        facultyDetailResponse.code( faculty.getCode() );
        facultyDetailResponse.name( faculty.getName() );
        facultyDetailResponse.description( faculty.getDescription() );

        return facultyDetailResponse.build();
    }
}
