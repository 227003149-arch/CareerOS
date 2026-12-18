package com.careeros.dashboard;

import com.careeros.application.Stage;
import com.careeros.common.Workspace;
import com.careeros.notification.NotificationService;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.careeros.dashboard.DashboardRepository.*;

@Service
class DashboardService {
    record Summary(String timeZone, long totalApplications, Map<Stage,Long> byStatus, long offers, long rejections,
                   long upcomingInterviewCount, List<Interview> upcomingInterviews, Progress skills, Progress goals,
                   List<Day> applicationActivity, List<Activity> recentActivity, List<Deadline> upcomingDeadlines,
                   long unreadNotifications) {}

    private final DashboardRepository data;
    private final NotificationService notifications;

    DashboardService(DashboardRepository data, NotificationService notifications) {
        this.data = data;
        this.notifications = notifications;
    }

    @Transactional
    Summary summary(UUID user) {
        long unread = notifications.refresh(user);
        ZoneId zone = Workspace.zone(notifications.preferences(user).timeZone());
        LocalDate today = LocalDate.now(zone);
        Map<Stage,Long> counts = new EnumMap<>(Stage.class);
        for (var stage : Stage.values()) counts.put(stage,0L);
        for (var count : data.counts(user)) counts.put(Stage.valueOf(count.status()),count.total());
        long total = counts.values().stream().mapToLong(Long::longValue).sum();
        return new Summary(zone.getId(),total,counts,counts.get(Stage.OFFERED),counts.get(Stage.REJECTED),
            data.upcomingCount(user),data.upcoming(user),data.skills(user),data.goals(user),
            data.activity(user,zone,today),data.recent(user),data.deadlines(user,today),unread);
    }
}
