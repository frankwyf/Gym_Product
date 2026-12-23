-- Run only after mobile-test-schema.sql and the mobile booking migration.
INSERT INTO customer(uid,username,password,profile,first_name,last_name,email,membership)
 VALUES (101,'fixture-member','__HASH__','default.png','Test','Member','member@example.test','free trail');
INSERT INTO account(aid,uid,balance,method,is_active) VALUES (201,101,100,'Wallet',1);
INSERT INTO facility(fid,fname) VALUES (1,'Fixture pool');
INSERT INTO venue(vid,fid,vname,price,status,capacity) VALUES (1,1,'Fixture lane',40,'available',1);
INSERT INTO coach(coaid,username,password,first_name,last_name,intro) VALUES
 (1,'fixture-coach','__HASH__','Test','Coach','Public introduction');
INSERT INTO course(couid,coaid,price,type,description,course_facility,course_venue,capability)
 VALUES (1,1,20,'Yoga','Fixture course',1,1,1);
