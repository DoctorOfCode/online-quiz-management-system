package com.quiz.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * Persistent entity storing global platform configuration settings.
 * Replaces transient in-memory settings so configuration survives server restarts
 * across both H2 and MySQL databases.
 */
@Entity
@Table(name = "system_settings")
public class SystemSettings extends BaseEntity {

    @Column(name = "platform_name", nullable = false, length = 150)
    private String platformName = "QuizMaster Online Quiz Platform";

    @Column(name = "default_time_limit_minutes", nullable = false)
    private Integer defaultTimeLimitMinutes = 15;

    @Column(name = "default_passing_score", nullable = false)
    private Integer defaultPassingScore = 50;

    @Column(name = "allow_registrations", nullable = false)
    private Boolean allowRegistrations = true;

    @Column(name = "maintenance_mode", nullable = false)
    private Boolean maintenanceMode = false;

    @Column(name = "announcement", length = 500)
    private String announcement = "Welcome to QuizMaster! Challenge yourself with timed assessments and track your progress.";

    public SystemSettings() {
    }

    public SystemSettings(String platformName, Integer defaultTimeLimitMinutes, Integer defaultPassingScore,
                          Boolean allowRegistrations, Boolean maintenanceMode, String announcement) {
        this.platformName = platformName;
        this.defaultTimeLimitMinutes = defaultTimeLimitMinutes;
        this.defaultPassingScore = defaultPassingScore;
        this.allowRegistrations = allowRegistrations;
        this.maintenanceMode = maintenanceMode;
        this.announcement = announcement;
    }

    public String getPlatformName() {
        return platformName;
    }

    public void setPlatformName(String platformName) {
        this.platformName = platformName;
    }

    public Integer getDefaultTimeLimitMinutes() {
        return defaultTimeLimitMinutes;
    }

    public void setDefaultTimeLimitMinutes(Integer defaultTimeLimitMinutes) {
        this.defaultTimeLimitMinutes = defaultTimeLimitMinutes;
    }

    public Integer getDefaultPassingScore() {
        return defaultPassingScore;
    }

    public void setDefaultPassingScore(Integer defaultPassingScore) {
        this.defaultPassingScore = defaultPassingScore;
    }

    public Boolean getAllowRegistrations() {
        return allowRegistrations;
    }

    public void setAllowRegistrations(Boolean allowRegistrations) {
        this.allowRegistrations = allowRegistrations;
    }

    public Boolean getMaintenanceMode() {
        return maintenanceMode;
    }

    public void setMaintenanceMode(Boolean maintenanceMode) {
        this.maintenanceMode = maintenanceMode;
    }

    public String getAnnouncement() {
        return announcement;
    }

    public void setAnnouncement(String announcement) {
        this.announcement = announcement;
    }
}
