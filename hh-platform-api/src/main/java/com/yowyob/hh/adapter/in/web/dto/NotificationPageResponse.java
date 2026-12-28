package com.yowyob.hh.adapter.in.web.dto;

import java.util.List;
import com.yowyob.hh.application.port.in.PageNotifications;

public record NotificationPageResponse(List<NotificationResponse> notifications, long total, long nonLuesCount) {

    public static NotificationPageResponse from(PageNotifications p) {
        return new NotificationPageResponse(p.notifications().stream().map(NotificationResponse::from).toList(),
                p.total(), p.nonLuesCount());
    }
}
