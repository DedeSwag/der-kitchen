-- 当前监控表无历史业务数据，直接改为多接收人模型。
-- 保持已执行的 V1/V2 不变，不增加外键或关联表。
ALTER TABLE sys_monitor_task
    ADD COLUMN recipient_ids JSONB NOT NULL DEFAULT '[]'::JSONB;

ALTER TABLE sys_monitor_task DROP COLUMN recipient_id;
ALTER TABLE sys_monitor_event DROP COLUMN recipient_id;

COMMENT ON COLUMN sys_monitor_task.recipient_ids IS '监控消息接收人 ID 数组';
