-- Review duplicate accounts and take a backup before applying to MySQL.
-- These queries must return no rows before the unique indexes are added.
SELECT username, COUNT(*) FROM customer GROUP BY username HAVING COUNT(*) > 1;
SELECT email, COUNT(*) FROM customer GROUP BY email HAVING COUNT(*) > 1;

ALTER TABLE customer ADD UNIQUE KEY uk_customer_username (username);
ALTER TABLE customer ADD UNIQUE KEY uk_customer_email (email);

CREATE TABLE mobile_booking_request (
  uid INT UNSIGNED NOT NULL,
  request_id CHAR(36) NOT NULL,
  payload VARCHAR(200) NOT NULL,
  reservation_id INT UNSIGNED NULL,
  bill_id INT UNSIGNED NULL,
  amount DECIMAL(9,2) NULL,
  PRIMARY KEY (uid, request_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Requests require an operator to verify retention obligations and fulfill them.
CREATE TABLE mobile_account_deletion_request (
  uid INT UNSIGNED NOT NULL PRIMARY KEY,
  status VARCHAR(20) NOT NULL DEFAULT 'pending',
  requested_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE posts MODIFY content VARCHAR(255) CHARACTER SET utf8mb4 NOT NULL;

-- Only posts explicitly approved by an operator are visible to other members.
CREATE TABLE mobile_post_review (
  pid INT UNSIGNED NOT NULL PRIMARY KEY,
  status VARCHAR(20) NOT NULL DEFAULT 'pending',
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE mobile_content_report (
  uid INT UNSIGNED NOT NULL,
  pid INT UNSIGNED NOT NULL,
  reason VARCHAR(20) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (uid,pid)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE mobile_blocked_author (
  uid INT UNSIGNED NOT NULL,
  author INT UNSIGNED NOT NULL,
  PRIMARY KEY (uid,author)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
