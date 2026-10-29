package com.example.tlu_gpms_system.features.notification.mapper;

import com.example.tlu_gpms_system.features.notification.dto.response.NotificationResponse;
import com.example.tlu_gpms_system.features.notification.entity.Notification;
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
public class NotificationMappingImpl implements NotificationMapping {

    @Override
    public NotificationResponse toNotiResponse(Notification n) {
        if ( n == null ) {
            return null;
        }

        NotificationResponse.NotificationResponseBuilder notificationResponse = NotificationResponse.builder();

        notificationResponse.message( n.getContent() );
        notificationResponse.read( n.isRead() );
        notificationResponse.createdAt( n.getCreatedAt() );
        notificationResponse.id( n.getId() );

        return notificationResponse.build();
    }

    @Override
    public List<NotificationResponse> toNotiListResponse(List<Notification> n) {
        if ( n == null ) {
            return null;
        }

        List<NotificationResponse> list = new ArrayList<NotificationResponse>( n.size() );
        for ( Notification notification : n ) {
            list.add( toNotiResponse( notification ) );
        }

        return list;
    }
}
