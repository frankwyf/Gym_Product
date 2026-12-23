-- Empty job registry for the synthetic admin service.
CREATE TABLE sys_job (
 job_id BIGINT PRIMARY KEY, job_name VARCHAR(100), job_group VARCHAR(50), invoke_target VARCHAR(500),
 cron_expression VARCHAR(255), misfire_policy VARCHAR(10), concurrent CHAR(1), status CHAR(1),
 create_by VARCHAR(64), create_time DATETIME, remark VARCHAR(500)
);
