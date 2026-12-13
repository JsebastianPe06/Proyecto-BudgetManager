CREATE TABLE admin_action_logs (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    admin_email TEXT NOT NULL,
    action TEXT NOT NULL,
    target_email TEXT NOT NULL,
    timestamp TEXT NOT NULL
);