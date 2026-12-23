-- Synthetic admin schema for the isolated N0 database only.
CREATE TABLE sys_user (
 user_id BIGINT PRIMARY KEY, dept_id BIGINT, user_name VARCHAR(50), nick_name VARCHAR(50),
 email VARCHAR(100), avatar VARCHAR(255), phonenumber VARCHAR(30), password VARCHAR(255),
 sex CHAR(1), status CHAR(1), del_flag CHAR(1), login_ip VARCHAR(50), login_date DATETIME,
 create_by VARCHAR(64), create_time DATETIME, update_by VARCHAR(64), update_time DATETIME, remark VARCHAR(500)
);
CREATE TABLE sys_dept (
 dept_id BIGINT PRIMARY KEY, parent_id BIGINT, dept_name VARCHAR(50), order_num INT, leader VARCHAR(50), status CHAR(1)
);
CREATE TABLE sys_role (
 role_id BIGINT PRIMARY KEY, role_name VARCHAR(50), role_key VARCHAR(50), role_sort INT,
 data_scope CHAR(1), status CHAR(1), del_flag CHAR(1)
);
CREATE TABLE sys_user_role (user_id BIGINT, role_id BIGINT, PRIMARY KEY(user_id, role_id));
CREATE TABLE sys_role_menu (role_id BIGINT, menu_id BIGINT, PRIMARY KEY(role_id, menu_id));
CREATE TABLE sys_menu (
 menu_id BIGINT PRIMARY KEY, parent_id BIGINT, menu_name VARCHAR(50), order_num INT,
 path VARCHAR(200), component VARCHAR(255), query VARCHAR(255), is_frame CHAR(1), is_cache CHAR(1),
 menu_type CHAR(1), visible CHAR(1), status CHAR(1), perms VARCHAR(100), icon VARCHAR(100)
);
CREATE TABLE sys_config (
 config_id BIGINT AUTO_INCREMENT PRIMARY KEY, config_name VARCHAR(100), config_key VARCHAR(100),
 config_value VARCHAR(255), config_type CHAR(1), create_by VARCHAR(64), create_time DATETIME,
 update_by VARCHAR(64), update_time DATETIME, remark VARCHAR(500)
);
CREATE TABLE sys_logininfor (
 info_id BIGINT AUTO_INCREMENT PRIMARY KEY, user_name VARCHAR(50), ipaddr VARCHAR(50),
 login_location VARCHAR(255), browser VARCHAR(100), os VARCHAR(100), status CHAR(1), msg VARCHAR(255), login_time DATETIME
);
INSERT INTO sys_dept VALUES (10,0,'Fixture',1,'test','0');
INSERT INTO sys_user(user_id,dept_id,user_name,nick_name,password,status,del_flag) VALUES
 (1,10,'fixture-admin','Admin','__HASH__','0','0'),
 (2,10,'fixture-reader','Reader','__HASH__','0','0'),
 (3,10,'fixture-none','No grants','__HASH__','0','0'),
 (4,10,'fixture-editor','Editor','__HASH__','0','0');
INSERT INTO sys_role VALUES (2,'Reader','reader',1,'1','0','0'),(3,'Editor','editor',2,'1','0','0');
INSERT INTO sys_user_role VALUES (2,2),(4,3);
INSERT INTO sys_menu(menu_id,parent_id,menu_name,order_num,path,component,is_frame,is_cache,menu_type,visible,status,perms,icon) VALUES
 (10,0,'Venue read',1,'','','1','0','F','0','0','gym:venue:read:all',''),
 (11,0,'Course read',2,'','','1','0','F','0','0','gym:course:read:all',''),
 (12,0,'Reservation read',3,'','','1','0','F','0','0','gym:reservation:read:all',''),
 (13,0,'Venue edit',4,'','','1','0','F','0','0','gym:venue:edit:all',''),
 (14,0,'Course edit',5,'','','1','0','F','0','0','gym:course:edit:all',''),
 (15,0,'Reservation edit',6,'','','1','0','F','0','0','gym:reservation:edit:all','');
INSERT INTO sys_role_menu VALUES (2,10),(2,11),(2,12),(3,10),(3,11),(3,12),(3,13),(3,14),(3,15);
INSERT INTO sys_config(config_name,config_key,config_value,config_type) VALUES
 ('Fixture captcha','sys.account.captchaOnOff','false','N');
