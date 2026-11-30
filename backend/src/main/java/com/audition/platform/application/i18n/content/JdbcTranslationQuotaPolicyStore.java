package com.audition.platform.application.i18n.content;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

@Repository
public class JdbcTranslationQuotaPolicyStore {

    private final JdbcTemplate jdbc;

    public JdbcTranslationQuotaPolicyStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public TranslationQuotaPolicyRow require() {
        return jdbc.queryForObject("""
                SELECT auto_translation_enabled, global_daily_billed_characters, global_monthly_billed_characters,
                       user_daily_billed_characters, user_monthly_billed_characters,
                       agency_daily_billed_characters, agency_monthly_billed_characters,
                       audition_force_cooldown_seconds, audition_force_max_per_day, agency_force_max_per_day,
                       updated_at, updated_by
                FROM platform_translation_quota_policy WHERE id = 1
                """, (rs, n) -> new TranslationQuotaPolicyRow(
                rs.getBoolean("auto_translation_enabled"),
                rs.getLong("global_daily_billed_characters"),
                rs.getLong("global_monthly_billed_characters"),
                rs.getLong("user_daily_billed_characters"),
                rs.getLong("user_monthly_billed_characters"),
                rs.getLong("agency_daily_billed_characters"),
                rs.getLong("agency_monthly_billed_characters"),
                rs.getInt("audition_force_cooldown_seconds"),
                rs.getInt("audition_force_max_per_day"),
                rs.getInt("agency_force_max_per_day"),
                rs.getTimestamp("updated_at").toInstant(),
                rs.getObject("updated_by", UUID.class)));
    }

    public void update(TranslationQuotaPolicyRow row) {
        jdbc.update("""
                UPDATE platform_translation_quota_policy
                SET auto_translation_enabled = ?, global_daily_billed_characters = ?, global_monthly_billed_characters = ?,
                    user_daily_billed_characters = ?, user_monthly_billed_characters = ?,
                    agency_daily_billed_characters = ?, agency_monthly_billed_characters = ?,
                    audition_force_cooldown_seconds = ?, audition_force_max_per_day = ?, agency_force_max_per_day = ?,
                    updated_at = ?, updated_by = ?
                WHERE id = 1
                """,
                row.autoTranslationEnabled(),
                row.globalDailyBilledCharacters(),
                row.globalMonthlyBilledCharacters(),
                row.userDailyBilledCharacters(),
                row.userMonthlyBilledCharacters(),
                row.agencyDailyBilledCharacters(),
                row.agencyMonthlyBilledCharacters(),
                row.auditionForceCooldownSeconds(),
                row.auditionForceMaxPerDay(),
                row.agencyForceMaxPerDay(),
                Timestamp.from(row.updatedAt()),
                row.updatedBy());
    }
}