-- 保留原始业务编号。旧日志没有操作时的摘要，不回填推测内容。
ALTER TABLE operation_logs ADD COLUMN detail VARCHAR(800) NULL;
