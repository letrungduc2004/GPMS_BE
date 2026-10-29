package com.example.tlu_gpms_system.features.account.mapper;

import com.example.tlu_gpms_system.features.account.dto.request.RoleRequest;
import com.example.tlu_gpms_system.features.account.dto.response.RoleResponse;
import com.example.tlu_gpms_system.features.account.entity.Permission;
import com.example.tlu_gpms_system.features.account.entity.Role;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-10-28T16:12:50+0700",
    comments = "version: 1.6.3, compiler: Eclipse JDT (IDE) 3.46.200.v20261008-1115, environment: Java 25.0.4.1 (Eclipse Adoptium)"
)
@Component
public class RoleMappingImpl implements RoleMapping {

    @Override
    public Role toRole(RoleRequest role) {
        if ( role == null ) {
            return null;
        }

        Role role1 = new Role();

        role1.setName( role.getRoleName() );
        role1.setDescription( role.getDescription() );

        return role1;
    }

    @Override
    public RoleResponse toRoleResponse(Role role) {
        if ( role == null ) {
            return null;
        }

        RoleResponse.RoleResponseBuilder roleResponse = RoleResponse.builder();

        roleResponse.roleName( role.getName() );
        roleResponse.permissionName( permissionSetToStringSet( role.getPermissions() ) );
        roleResponse.description( role.getDescription() );

        return roleResponse.build();
    }

    @Override
    public List<RoleResponse> toRoleListResponse(List<Role> role) {
        if ( role == null ) {
            return null;
        }

        List<RoleResponse> list = new ArrayList<RoleResponse>( role.size() );
        for ( Role role1 : role ) {
            list.add( toRoleResponse( role1 ) );
        }

        return list;
    }

    protected Set<String> permissionSetToStringSet(Set<Permission> set) {
        if ( set == null ) {
            return null;
        }

        Set<String> set1 = new LinkedHashSet<String>( Math.max( (int) ( set.size() / .75f ) + 1, 16 ) );
        for ( Permission permission : set ) {
            set1.add( custom( permission ) );
        }

        return set1;
    }
}
