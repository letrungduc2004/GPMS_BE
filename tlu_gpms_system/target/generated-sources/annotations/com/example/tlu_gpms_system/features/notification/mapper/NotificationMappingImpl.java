package com.example.tlu_gpms_system.features.notification.mapper;

import com.example.tlu_gpms_system.features.notification.dto.response.NotificationResponse;
import com.example.tlu_gpms_system.features.notification.entity.Notification;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-10-29T15:09:34+0700",
    comments = "version: 1.6.3, compiler: javac, environment: Java 17.0.12 (Oracle Corporation)"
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
        notificationResponse.id( n.getId() );
        notificationResponse.createdAt( n.getCreatedAt() );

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
