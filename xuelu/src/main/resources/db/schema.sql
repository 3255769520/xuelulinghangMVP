-- 创建数据库并设置字符集为 utf8mb4，完美支持生僻字和 Emoji 标签
CREATE DATABASE IF NOT EXISTS `campus_path_db` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE `campus_path_db`;

-- 1. 学生基本信息表 (Student)
CREATE TABLE `student` (
  `id`              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '系统主键ID',
  `student_no`      VARCHAR(20)     NOT NULL COMMENT '学号(如: 202409001)',
  `real_name`       VARCHAR(50)     NOT NULL COMMENT '学生姓名',
  `major`           VARCHAR(100)    NOT NULL COMMENT '所属专业(如: 计算机科学与技术)',
  `enrollment_year` INT             NOT NULL COMMENT '入学年份(如: 2024)',
  `is_deleted`      TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '逻辑删除: 0-未删除, 1-已删除',
  `created_at`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_student_no` (`student_no`) -- 确保学号唯一
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学生基本信息表';

-- 2. 课程字典与标准培养方案表 (Course_Dictionary)
-- 涵盖了用户导入的或学校抓取的标准课程信息
CREATE TABLE `course_dictionary` (
  `id`               BIGINT UNSIGNED  NOT NULL AUTO_INCREMENT COMMENT '系统主键ID',
  `course_code`      VARCHAR(50)      NOT NULL COMMENT '课程代码/编号',
  `course_name`      VARCHAR(100)     NOT NULL COMMENT '课程名称',
  `teacher_name`     VARCHAR(50)      DEFAULT NULL COMMENT '授课教师',
  `credit`           DECIMAL(3,1)     NOT NULL COMMENT '学分(如: 2.5)',
  `course_type`      VARCHAR(20)      NOT NULL COMMENT '课程类型: MANDATORY(必修), ELECTIVE(选修)',
  `time_slot_mask`   VARCHAR(84)      NOT NULL DEFAULT '' COMMENT '时间槽位图(84位BitSet序列化字符串,每位对应一个课时)',
  `time_description` VARCHAR(100)     DEFAULT NULL COMMENT '上课时间人类可读文本(如: 周一1-2节)',
  `is_deleted`       TINYINT(1)       NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `created_at`       DATETIME         NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at`       DATETIME         NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_course_type` (`course_type`) -- 加速按选修/必修分类查询
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='课程字典与标准排课原材料表';

-- 3. 用户排课结果关联表 (Schedule_Result)
-- 记录学生最终生成的课表，并支持重修标记
CREATE TABLE `schedule_result` (
  `id`            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '系统主键ID',
  `student_id`    BIGINT UNSIGNED NOT NULL COMMENT '关联学生表ID',
  `course_id`     BIGINT UNSIGNED NOT NULL COMMENT '关联课程字典表ID',
  `term_name`     VARCHAR(20)     NOT NULL COMMENT '所属学期(如: 2026-Fall)',
  `select_status` VARCHAR(20)     NOT NULL DEFAULT 'SELECTED' COMMENT '状态: SELECTED(已排入), RETAKE(重修插入)',
  `is_deleted`    TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `created_at`    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at`    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_student_course_term` (`student_id`, `course_id`, `term_name`), -- 核心防抖：同一学期同一个人不能排同一门课两次
  KEY `idx_student_term` (`student_id`, `term_name`) -- 加速查询某学生某学期的完整课表
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学生排课结果关联表';
