package com.yowyob.hh.application.port.in;

import java.util.List;
import com.yowyob.hh.domain.model.Notification;

public record PageNotifications(List<Notification> notifications, long total, long nonLuesCount) {
}
