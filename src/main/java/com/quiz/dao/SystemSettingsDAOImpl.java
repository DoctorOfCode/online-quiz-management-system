package com.quiz.dao;

import com.quiz.model.SystemSettings;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Pure JDBC implementation of SystemSettingsDAO using PreparedStatements and HikariCP DataSource.
 */
@Repository("systemSettingsJdbcDAO")
public class SystemSettingsDAOImpl implements SystemSettingsDAO {

    private final DataSource dataSource;

    public SystemSettingsDAOImpl(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public Optional<SystemSettings> getActiveSettings() {
        String sql = "SELECT id, platform_name, default_time_limit_minutes, default_passing_score, " +
                "allow_registrations, maintenance_mode, announcement, created_at, updated_at " +
                "FROM system_settings ORDER BY id ASC LIMIT 1";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return Optional.of(mapRow(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Database error reading system settings", e);
        }
        return Optional.empty();
    }

    @Override
    public SystemSettings saveOrUpdate(SystemSettings settings) {
        LocalDateTime now = LocalDateTime.now();
        if (settings.getId() == null) {
            String sql = "INSERT INTO system_settings (platform_name, default_time_limit_minutes, default_passing_score, " +
                    "allow_registrations, maintenance_mode, announcement, created_at, updated_at) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
            try (Connection conn = dataSource.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, settings.getPlatformName());
                ps.setInt(2, settings.getDefaultTimeLimitMinutes());
                ps.setInt(3, settings.getDefaultPassingScore());
                ps.setBoolean(4, Boolean.TRUE.equals(settings.getAllowRegistrations()));
                ps.setBoolean(5, Boolean.TRUE.equals(settings.getMaintenanceMode()));
                ps.setString(6, settings.getAnnouncement());
                ps.setTimestamp(7, Timestamp.valueOf(now));
                ps.setTimestamp(8, Timestamp.valueOf(now));
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        settings.setId(keys.getLong(1));
                    }
                }
                settings.setCreatedAt(now);
                settings.setUpdatedAt(now);
                return settings;
            } catch (SQLException e) {
                throw new RuntimeException("Database error inserting system settings", e);
            }
        } else {
            String sql = "UPDATE system_settings SET platform_name = ?, default_time_limit_minutes = ?, " +
                    "default_passing_score = ?, allow_registrations = ?, maintenance_mode = ?, " +
                    "announcement = ?, updated_at = ? WHERE id = ?";
            try (Connection conn = dataSource.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, settings.getPlatformName());
                ps.setInt(2, settings.getDefaultTimeLimitMinutes());
                ps.setInt(3, settings.getDefaultPassingScore());
                ps.setBoolean(4, Boolean.TRUE.equals(settings.getAllowRegistrations()));
                ps.setBoolean(5, Boolean.TRUE.equals(settings.getMaintenanceMode()));
                ps.setString(6, settings.getAnnouncement());
                ps.setTimestamp(7, Timestamp.valueOf(now));
                ps.setLong(8, settings.getId());
                ps.executeUpdate();
                settings.setUpdatedAt(now);
                return settings;
            } catch (SQLException e) {
                throw new RuntimeException("Database error updating system settings", e);
            }
        }
    }

    private SystemSettings mapRow(ResultSet rs) throws SQLException {
        SystemSettings s = new SystemSettings();
        s.setId(rs.getLong("id"));
        s.setPlatformName(rs.getString("platform_name"));
        s.setDefaultTimeLimitMinutes(rs.getInt("default_time_limit_minutes"));
        s.setDefaultPassingScore(rs.getInt("default_passing_score"));
        s.setAllowRegistrations(rs.getBoolean("allow_registrations"));
        s.setMaintenanceMode(rs.getBoolean("maintenance_mode"));
        s.setAnnouncement(rs.getString("announcement"));
        Timestamp cat = rs.getTimestamp("created_at");
        if (cat != null) s.setCreatedAt(cat.toLocalDateTime());
        Timestamp uat = rs.getTimestamp("updated_at");
        if (uat != null) s.setUpdatedAt(uat.toLocalDateTime());
        return s;
    }
}
