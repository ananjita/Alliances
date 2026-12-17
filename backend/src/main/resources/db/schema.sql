-- Alliances clean-start schema for MySQL 8. Run against a new database.
-- This file is explicit; the application does not mutate the schema.
CREATE TABLE users (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  email VARCHAR(254) NOT NULL UNIQUE,
  password_hash VARCHAR(100) NOT NULL,
  role ENUM('STUDENT','TEACHER') NOT NULL,
  name VARCHAR(100) NOT NULL,
  username VARCHAR(30) NOT NULL UNIQUE,
  college VARCHAR(160) NOT NULL,
  department VARCHAR(120) NOT NULL,
  pronouns VARCHAR(40) NULL,
  student_year VARCHAR(40) NULL,
  designation VARCHAR(100) NULL,
  bio VARCHAR(500) NULL,
  avatar_url VARCHAR(500) NULL,
  github_url VARCHAR(300) NULL,
  linkedin_url VARCHAR(300) NULL,
  leetcode_url VARCHAR(300) NULL,
  other_link VARCHAR(300) NULL,
  mentor_available BOOLEAN NOT NULL DEFAULT FALSE,
  verification_status ENUM('UNVERIFIED','PENDING','VERIFIED','REJECTED') NOT NULL DEFAULT 'UNVERIFIED',
  account_status ENUM('ACTIVE','SUSPENDED','DELETED') NOT NULL DEFAULT 'ACTIVE',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT chk_user_role_detail CHECK ((role='STUDENT' AND student_year IS NOT NULL AND designation IS NULL) OR (role='TEACHER' AND designation IS NOT NULL AND student_year IS NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE user_skills (
  user_id BIGINT NOT NULL,
  skill VARCHAR(60) NOT NULL,
  PRIMARY KEY(user_id, skill),
  FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE content_posts (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  author_id BIGINT NOT NULL,
  post_type ENUM('TEAMUP','RESEARCH','MENTORSHIP_NEED','IDEA','SURVEY','SHOWCASE') NOT NULL,
  title VARCHAR(160) NOT NULL,
  body TEXT NOT NULL,
  status ENUM('OPEN','CLOSED','EXPIRED','ARCHIVED') NOT NULL DEFAULT 'OPEN',
  visibility ENUM('CAMPUS','PUBLIC') NOT NULL DEFAULT 'CAMPUS',
  deadline DATE NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  FOREIGN KEY(author_id) REFERENCES users(id),
  INDEX idx_posts_type_status_created(post_type,status,created_at),
  INDEX idx_posts_author(author_id,created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE post_details (
  post_id BIGINT PRIMARY KEY,
  opportunity_kind ENUM('STUDENT_IDEA','TEACHER_OPPORTUNITY','RESEARCH','PATENT') NULL,
  team_size SMALLINT UNSIGNED NULL,
  idea_summary VARCHAR(500) NULL,
  link_url VARCHAR(500) NULL,
  FOREIGN KEY(post_id) REFERENCES content_posts(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE post_skills (
  post_id BIGINT NOT NULL,
  skill VARCHAR(60) NOT NULL,
  PRIMARY KEY(post_id,skill),
  FOREIGN KEY(post_id) REFERENCES content_posts(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE join_requests (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  post_id BIGINT NOT NULL,
  requester_id BIGINT NOT NULL,
  note VARCHAR(1000) NULL,
  status ENUM('PENDING','ACCEPTED','REJECTED','EXPIRED','WITHDRAWN') NOT NULL DEFAULT 'PENDING',
  response_note VARCHAR(500) NULL,
  sys_note VARCHAR(500) NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  decided_at TIMESTAMP NULL,
  UNIQUE KEY uq_request_post_user(post_id,requester_id),
  FOREIGN KEY(post_id) REFERENCES content_posts(id),
  FOREIGN KEY(requester_id) REFERENCES users(id),
  INDEX idx_requests_owner_status(status,created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE comments (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  post_id BIGINT NOT NULL,
  author_id BIGINT NOT NULL,
  body VARCHAR(3000) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY(post_id) REFERENCES content_posts(id) ON DELETE CASCADE,
  FOREIGN KEY(author_id) REFERENCES users(id),
  INDEX idx_comments_post(post_id,created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE mentorship_offers (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  post_id BIGINT NOT NULL,
  mentor_id BIGINT NOT NULL,
  message VARCHAR(1500) NOT NULL,
  status ENUM('OFFERED','ACCEPTED','DECLINED','WITHDRAWN') NOT NULL DEFAULT 'OFFERED',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_mentor_offer(post_id,mentor_id),
  FOREIGN KEY(post_id) REFERENCES content_posts(id) ON DELETE CASCADE,
  FOREIGN KEY(mentor_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE surveys (
  post_id BIGINT PRIMARY KEY,
  allow_multiple_responses BOOLEAN NOT NULL DEFAULT FALSE,
  closes_at TIMESTAMP NULL,
  FOREIGN KEY(post_id) REFERENCES content_posts(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE survey_questions (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  survey_id BIGINT NOT NULL,
  prompt VARCHAR(1000) NOT NULL,
  question_type ENUM('SHORT_TEXT','LONG_TEXT','SINGLE_CHOICE','MULTIPLE_CHOICE','RATING') NOT NULL,
  position SMALLINT UNSIGNED NOT NULL,
  required_answer BOOLEAN NOT NULL DEFAULT TRUE,
  UNIQUE KEY uq_question_position(survey_id,position),
  FOREIGN KEY(survey_id) REFERENCES surveys(post_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE survey_options (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  question_id BIGINT NOT NULL,
  label VARCHAR(250) NOT NULL,
  position SMALLINT UNSIGNED NOT NULL,
  UNIQUE KEY uq_option_position(question_id,position),
  FOREIGN KEY(question_id) REFERENCES survey_questions(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE survey_responses (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  survey_id BIGINT NOT NULL,
  respondent_id BIGINT NOT NULL,
  submitted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_one_response_per_user(survey_id,respondent_id),
  FOREIGN KEY(survey_id) REFERENCES surveys(post_id) ON DELETE CASCADE,
  FOREIGN KEY(respondent_id) REFERENCES users(id),
  INDEX idx_responses_survey(survey_id,submitted_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE survey_answers (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  response_id BIGINT NOT NULL,
  question_id BIGINT NOT NULL,
  answer_text TEXT NULL,
  option_id BIGINT NULL,
  FOREIGN KEY(response_id) REFERENCES survey_responses(id) ON DELETE CASCADE,
  FOREIGN KEY(question_id) REFERENCES survey_questions(id),
  FOREIGN KEY(option_id) REFERENCES survey_options(id),
  INDEX idx_answers_question(question_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE showcase_media (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  post_id BIGINT NOT NULL,
  media_url VARCHAR(1000) NOT NULL,
  caption VARCHAR(300) NULL,
  position SMALLINT UNSIGNED NOT NULL DEFAULT 0,
  FOREIGN KEY(post_id) REFERENCES content_posts(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE post_reactions (
  post_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  reaction ENUM('LIKE','INSIGHTFUL','CELEBRATE') NOT NULL DEFAULT 'LIKE',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY(post_id,user_id),
  FOREIGN KEY(post_id) REFERENCES content_posts(id) ON DELETE CASCADE,
  FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE notifications (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  actor_id BIGINT NULL,
  post_id BIGINT NULL,
  event_type VARCHAR(40) NOT NULL,
  message VARCHAR(500) NOT NULL,
  read_at TIMESTAMP NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE,
  FOREIGN KEY(actor_id) REFERENCES users(id) ON DELETE SET NULL,
  FOREIGN KEY(post_id) REFERENCES content_posts(id) ON DELETE SET NULL,
  INDEX idx_notifications_user(user_id,read_at,created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE conversations (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  post_id BIGINT NOT NULL UNIQUE,
  owner_id BIGINT NOT NULL,
  title VARCHAR(160) NOT NULL,
  closed BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY(post_id) REFERENCES content_posts(id),
  FOREIGN KEY(owner_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE conversation_members (
  conversation_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  joined_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY(conversation_id,user_id),
  FOREIGN KEY(conversation_id) REFERENCES conversations(id) ON DELETE CASCADE,
  FOREIGN KEY(user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE messages (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  conversation_id BIGINT NOT NULL,
  sender_id BIGINT NULL,
  body VARCHAR(3000) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY(conversation_id) REFERENCES conversations(id) ON DELETE CASCADE,
  FOREIGN KEY(sender_id) REFERENCES users(id) ON DELETE SET NULL,
  INDEX idx_messages_conversation(conversation_id,created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
