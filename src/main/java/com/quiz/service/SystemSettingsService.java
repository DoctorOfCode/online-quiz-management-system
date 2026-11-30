package com.quiz.service;

import com.quiz.dto.SystemSettingsDto;
import com.quiz.model.SystemSettings;
import com.quiz.repository.SystemSettingsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service managing database-persisted platform configuration settings.
 */
@Service
public class SystemSettingsService {

    private final SystemSettingsRepository settingsRepository;

    public SystemSettingsService(SystemSettingsRepository settingsRepository) {
        this.settingsRepository = settingsRepository;
    }

    @Transactional
    public SystemSettings getOrCreateEntity() {
        return settingsRepository.findTopByOrderByIdAsc()
                .orElseGet(() -> settingsRepository.save(new SystemSettings()));
    }

    @Transactional(readOnly = true)
    public SystemSettingsDto getSettings() {
        SystemSettings s = settingsRepository.findTopByOrderByIdAsc()
                .orElseGet(SystemSettings::new);
        return mapToDto(s);
    }

    @Transactional
    public SystemSettingsDto updateSettings(SystemSettingsDto dto) {
        SystemSettings entity = getOrCreateEntity();
        if (dto != null) {
            if (dto.getPlatformName() != null && !dto.getPlatformName().isBlank()) {
                entity.setPlatformName(dto.getPlatformName().trim());
            }
            if (dto.getDefaultTimeLimitMinutes() != null && dto.getDefaultTimeLimitMinutes() >= 1) {
                entity.setDefaultTimeLimitMinutes(Math.min(180, dto.getDefaultTimeLimitMinutes()));
            }
            if (dto.getDefaultPassingScore() != null) {
                int clampedPass = Math.max(0, Math.min(100, dto.getDefaultPassingScore()));
                entity.setDefaultPassingScore(clampedPass);
            }
            if (dto.getAllowRegistrations() != null) {
                entity.setAllowRegistrations(dto.getAllowRegistrations());
            }
            if (dto.getMaintenanceMode() != null) {
                entity.setMaintenanceMode(dto.getMaintenanceMode());
            }
            if (dto.getAnnouncement() != null) {
                entity.setAnnouncement(dto.getAnnouncement().trim());
            }
        }
        SystemSettings saved = settingsRepository.save(entity);
        return mapToDto(saved);
    }

    @Transactional(readOnly = true)
    public boolean isRegistrationAllowed() {
        return settingsRepository.findTopByOrderByIdAsc()
                .map(s -> Boolean.TRUE.equals(s.getAllowRegistrations()))
                .orElse(true);
    }

    @Transactional(readOnly = true)
    public boolean isMaintenanceMode() {
        return settingsRepository.findTopByOrderByIdAsc()
                .map(s -> Boolean.TRUE.equals(s.getMaintenanceMode()))
                .orElse(false);
    }

    private SystemSettingsDto mapToDto(SystemSettings s) {
        return new SystemSettingsDto(
                s.getPlatformName(),
                s.getDefaultTimeLimitMinutes(),
                s.getDefaultPassingScore(),
                s.getAllowRegistrations(),
                s.getMaintenanceMode(),
                s.getAnnouncement()
        );
    }
}
