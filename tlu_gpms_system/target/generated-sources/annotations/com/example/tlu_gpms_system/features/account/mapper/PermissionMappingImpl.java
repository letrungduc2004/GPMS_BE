package com.example.tlu_gpms_system.features.account.mapper;

import com.example.tlu_gpms_system.features.account.dto.request.PermissionRequest;
import com.example.tlu_gpms_system.features.account.dto.response.PermissionResponse;
import com.example.tlu_gpms_system.features.account.entity.Permission;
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
public class PermissionMappingImpl implements PermissionMapping {

    @Override
    public Permission toPermision(PermissionRequest request) {
        if ( request == null ) {
            return null;
        }

        Permission permission = new Permission();

        permission.setName( request.getPermissionName() );
        permission.setDescription( request.getDescription() );

        return permission;
    }

    @Override
    public void toPermissionUpdate(Permission permission, PermissionRequest request) {
        if ( request == null ) {
            return;
        }

        if ( request.getDescription() != null ) {
            permission.setDescription( request.getDescription() );
        }
    }

    @Override
    public PermissionResponse toPermissionResponse(Permission request) {
        if ( request == null ) {
            return null;
        }

        PermissionResponse.PermissionResponseBuilder permissionResponse = PermissionResponse.builder();

        permissionResponse.permissionName( request.getName() );
        permissionResponse.description( request.getDescription() );

        return permissionResponse.build();
    }

    @Override
    public List<PermissionResponse> toPermissionListResponse(List<Permission> request) {
        if ( request == null ) {
            return null;
        }

        List<PermissionResponse> list = new ArrayList<PermissionResponse>( request.size() );
        for ( Permission permission : request ) {
            list.add( toPermissionResponse( permission ) );
        }

        return list;
    }
}
