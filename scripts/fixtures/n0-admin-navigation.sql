-- Additional columns used by the admin MyBatis mappers and synthetic navigation.
ALTER TABLE sys_role ADD COLUMN menu_check_strictly CHAR(1) DEFAULT '1',
 ADD COLUMN dept_check_strictly CHAR(1) DEFAULT '1', ADD COLUMN create_time DATETIME, ADD COLUMN remark VARCHAR(500);
ALTER TABLE sys_menu ADD COLUMN create_time DATETIME;
INSERT INTO sys_menu(menu_id,parent_id,menu_name,order_num,path,component,is_frame,is_cache,menu_type,visible,status,perms,icon) VALUES
 (100,0,'Gym',1,'tool','Layout','1','0','M','0','0','','el-icon-menu'),
 (101,100,'Venues',1,'facility','tool/facility/index','1','0','C','0','0','',''),
 (102,100,'Courses',2,'course','tool/course/index','1','0','C','0','0','',''),
 (103,100,'Reservations',3,'reservation','tool/reservation/index','1','0','C','0','0','','');
INSERT INTO sys_role_menu VALUES (2,100),(2,101),(2,102),(2,103),(3,100),(3,101),(3,102),(3,103);
