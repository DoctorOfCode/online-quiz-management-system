package com.quiz.dao;

import com.quiz.model.SystemSettings;
import java.util.Optional;

/**
 * Data Access Object (DAO) interface for platform-wide SystemSettings persistence via JDBC.
 */
public interface SystemSettingsDAO {
    Optional<SystemSettings> getActiveSettings();
    SystemSettings saveOrUpdate(SystemSettings settings);
}
