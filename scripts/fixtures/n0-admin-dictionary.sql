CREATE TABLE sys_dict_data (
 dict_code BIGINT AUTO_INCREMENT PRIMARY KEY, dict_sort INT, dict_label VARCHAR(100), dict_value VARCHAR(100),
 dict_type VARCHAR(100), css_class VARCHAR(100), list_class VARCHAR(100), is_default CHAR(1), status CHAR(1),
 create_by VARCHAR(64), create_time DATETIME, update_by VARCHAR(64), update_time DATETIME, remark VARCHAR(500)
);
