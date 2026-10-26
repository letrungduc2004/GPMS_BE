package com.example.tlu_gpms_system.features.faculty.mapper;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.faculty.dto.request.MajorCreationRequest;
import com.example.tlu_gpms_system.features.faculty.dto.request.MajorUpdateRequest;
import com.example.tlu_gpms_system.features.faculty.dto.response.MajorResponse;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-10-26T17:29:55+0700",
    comments = "version: 1.6.3, compiler: javac, environment: Java 17.0.12 (Oracle Corporation)"
)
@Component
public class MajorMappingImpl implements MajorMapping {

    @Override
    public Major toEntity(MajorCreationRequest request) {
        if ( request == null ) {
            return null;
        }

        Major.MajorBuilder major = Major.builder();

        major.code( request.getCode() );
        major.name( request.getName() );
        major.description( request.getDescription() );
        major.status( request.getStatus() );

        return major.build();
    }

    @Override
    public void toUpdate(Major entity, MajorUpdateRequest request) {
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
    public MajorResponse toResponse(Major major) {
        if ( major == null ) {
            return null;
        }

        MajorResponse.MajorResponseBuilder majorResponse = MajorResponse.builder();

        majorResponse.publicId( major.getPublicId() );
        majorResponse.status( mapMajorStatusDescription( major ) );
        majorResponse.statusCode( major.getStatus() );
        majorResponse.headAccountId( majorHeadId( major ) );
        majorResponse.headFullName( mapHeadFullName( major.getHead() ) );
        majorResponse.code( major.getCode() );
        majorResponse.name( major.getName() );
        majorResponse.description( major.getDescription() );

        return majorResponse.build();
    }

    private Long majorHeadId(Major major) {
        Account head = major.getHead();
        if ( head == null ) {
            return null;
        }
        return head.getId();
    }
}
