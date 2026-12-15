CREATE INDEX IF NOT EXISTS idx_notification_lectures_username
    ON notification_lectures (username, notification_id);
