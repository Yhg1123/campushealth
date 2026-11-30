CREATE TABLE ai_generation_logs (
 id VARCHAR(48) PRIMARY KEY, actor_id VARCHAR(48) NOT NULL, kind VARCHAR(40) NOT NULL,
 target_id VARCHAR(48) NOT NULL, provider VARCHAR(30) NOT NULL, model VARCHAR(80) NOT NULL,
 status VARCHAR(30) NOT NULL, created_at TIMESTAMP NOT NULL,
 FOREIGN KEY (actor_id) REFERENCES sys_users(id)
);
