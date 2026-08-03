-- Rich, repeatable local demo data for manual product testing.
-- All demo accounts use the local-only password: LocalDemo123!

SET @demo_password_hash =
    '$2a$10$q5Z9KxA3kUt6eHkXQUOz3eRpUqHtMpNBwCRuWg1utLvlZEpHKALIS';
SET @demo_now = CURRENT_TIMESTAMP(3);

-- Main applicant used for manual testing.
INSERT INTO applicant_account (
    id, username, password_hash, password_algorithm, nickname,
    phone, email, status, created_at, updated_at
) VALUES (
    1200, 'liyuchuan', @demo_password_hash, 'BCRYPT', '李瑜川',
    '13800001200', 'liyuchuan.local@example.test', 'ACTIVE',
    DATE_SUB(@demo_now, INTERVAL 120 DAY), @demo_now
)
ON DUPLICATE KEY UPDATE
    password_hash = VALUES(password_hash),
    nickname = VALUES(nickname),
    status = 'ACTIVE',
    updated_at = @demo_now;

INSERT INTO applicant_profile (
    applicant_id, gender, school_name, major_name, education_level,
    graduation_year, version
) VALUES (
    1200, 'UNSPECIFIED', '华南理工大学', '计算机科学与技术',
    'BACHELOR', 2026, 0
)
ON DUPLICATE KEY UPDATE
    school_name = VALUES(school_name),
    major_name = VALUES(major_name),
    education_level = VALUES(education_level),
    graduation_year = VALUES(graduation_year);

-- Approved companies use familiar real-world names for local display only.
INSERT INTO company (
    id, name, industry, city, address, website_url, recruitment_url,
    scale_code, description, review_status, profile_version, submitted_at,
    created_at, updated_at
) VALUES
    (21201, '腾讯科技', '互联网与游戏', '深圳', '深圳市南山区科技园',
     'https://www.tencent.com', 'https://join.qq.com', 5,
     '面向全球用户提供社交、内容、云计算与数字科技服务。',
     'APPROVED', 1, DATE_SUB(@demo_now, INTERVAL 90 DAY),
     DATE_SUB(@demo_now, INTERVAL 100 DAY), @demo_now),
    (21202, '阿里巴巴', '电子商务与云计算', '杭州', '杭州市余杭区西溪园区',
     'https://www.alibabagroup.com', 'https://talent.alibaba.com', 5,
     '覆盖电子商务、云计算、物流与数字化服务的综合科技企业。',
     'APPROVED', 1, DATE_SUB(@demo_now, INTERVAL 86 DAY),
     DATE_SUB(@demo_now, INTERVAL 96 DAY), @demo_now),
    (21203, '字节跳动', '互联网与人工智能', '北京', '北京市海淀区知春路',
     'https://www.bytedance.com', 'https://jobs.bytedance.com', 5,
     '以内容平台、协作工具和人工智能技术服务全球用户。',
     'APPROVED', 1, DATE_SUB(@demo_now, INTERVAL 82 DAY),
     DATE_SUB(@demo_now, INTERVAL 92 DAY), @demo_now),
    (21204, '美团', '本地生活服务', '北京', '北京市朝阳区望京东路',
     'https://www.meituan.com', 'https://zhaopin.meituan.com', 5,
     '通过科技连接消费者和商家，提供丰富的本地生活服务。',
     'APPROVED', 1, DATE_SUB(@demo_now, INTERVAL 78 DAY),
     DATE_SUB(@demo_now, INTERVAL 88 DAY), @demo_now),
    (21205, '京东科技', '供应链与数字科技', '北京', '北京市大兴区京东总部',
     'https://www.jd.com', 'https://campus.jd.com', 5,
     '聚焦供应链、零售基础设施与企业数字化技术服务。',
     'APPROVED', 1, DATE_SUB(@demo_now, INTERVAL 74 DAY),
     DATE_SUB(@demo_now, INTERVAL 84 DAY), @demo_now),
    (21206, '小米科技', '智能硬件与互联网', '北京', '北京市海淀区小米科技园',
     'https://www.mi.com', 'https://hr.xiaomi.com', 5,
     '以手机、智能硬件和 IoT 平台构建智能生活生态。',
     'APPROVED', 1, DATE_SUB(@demo_now, INTERVAL 70 DAY),
     DATE_SUB(@demo_now, INTERVAL 80 DAY), @demo_now),
    (21207, '网易', '互联网与在线服务', '杭州', '杭州市滨江区网易园区',
     'https://www.163.com', 'https://campus.163.com', 5,
     '提供游戏、音乐、教育、传媒和企业服务等互联网产品。',
     'APPROVED', 1, DATE_SUB(@demo_now, INTERVAL 66 DAY),
     DATE_SUB(@demo_now, INTERVAL 76 DAY), @demo_now),
    (21208, '携程旅行', '在线旅游', '上海', '上海市长宁区金钟路',
     'https://www.ctrip.com', 'https://jobs.ctrip.com', 5,
     '提供住宿、交通、度假和商旅管理等一站式旅行服务。',
     'APPROVED', 1, DATE_SUB(@demo_now, INTERVAL 62 DAY),
     DATE_SUB(@demo_now, INTERVAL 72 DAY), @demo_now)
ON DUPLICATE KEY UPDATE
    name = VALUES(name),
    industry = VALUES(industry),
    city = VALUES(city),
    address = VALUES(address),
    website_url = VALUES(website_url),
    recruitment_url = VALUES(recruitment_url),
    scale_code = VALUES(scale_code),
    description = VALUES(description),
    review_status = 'APPROVED',
    submitted_at = VALUES(submitted_at),
    updated_at = @demo_now;

INSERT INTO enterprise_account (
    id, username, password_hash, password_algorithm, company_id,
    status, created_at, updated_at
) VALUES
    (20201, 'enterprise-tencent', @demo_password_hash, 'BCRYPT', 21201,
     'ACTIVE', DATE_SUB(@demo_now, INTERVAL 100 DAY), @demo_now),
    (20202, 'enterprise-alibaba', @demo_password_hash, 'BCRYPT', 21202,
     'ACTIVE', DATE_SUB(@demo_now, INTERVAL 96 DAY), @demo_now),
    (20203, 'enterprise-bytedance', @demo_password_hash, 'BCRYPT', 21203,
     'ACTIVE', DATE_SUB(@demo_now, INTERVAL 92 DAY), @demo_now),
    (20204, 'enterprise-meituan', @demo_password_hash, 'BCRYPT', 21204,
     'ACTIVE', DATE_SUB(@demo_now, INTERVAL 88 DAY), @demo_now),
    (20205, 'enterprise-jd', @demo_password_hash, 'BCRYPT', 21205,
     'ACTIVE', DATE_SUB(@demo_now, INTERVAL 84 DAY), @demo_now),
    (20206, 'enterprise-xiaomi', @demo_password_hash, 'BCRYPT', 21206,
     'ACTIVE', DATE_SUB(@demo_now, INTERVAL 80 DAY), @demo_now),
    (20207, 'enterprise-netease', @demo_password_hash, 'BCRYPT', 21207,
     'ACTIVE', DATE_SUB(@demo_now, INTERVAL 76 DAY), @demo_now),
    (20208, 'enterprise-ctrip', @demo_password_hash, 'BCRYPT', 21208,
     'ACTIVE', DATE_SUB(@demo_now, INTERVAL 72 DAY), @demo_now)
ON DUPLICATE KEY UPDATE
    password_hash = VALUES(password_hash),
    status = 'ACTIVE',
    updated_at = @demo_now;

-- Keep the standard enterprise login on a complete, testable business chain.
UPDATE company
SET review_status = 'APPROVED',
    submitted_at = COALESCE(submitted_at, DATE_SUB(@demo_now, INTERVAL 60 DAY)),
    updated_at = @demo_now
WHERE id = 21001 AND name = '星途人才科技';

UPDATE enterprise_account
SET status = 'ACTIVE',
    updated_at = @demo_now
WHERE id = 2001 AND username = 'demo' AND company_id = 21001;

-- Twenty-five public jobs covering backend, frontend, AI, data and product.
INSERT INTO job_position (
    id, company_id, title, employment_type, city, address,
    salary_min, salary_max, experience_level, education_level,
    major_requirement, description, requirements, responsibilities,
    urgent, lifecycle_status, version, content_version,
    submitted_content_version, approved_content_version,
    submitted_at, published_at, expires_at, created_at, updated_at
) VALUES
    (31201, 21201, 'Java 后端开发工程师', 'CAMPUS_FULL_TIME', '深圳',
     '深圳市南山区科技园', 18000, 30000, 'FRESH_GRADUATE', 'BACHELOR',
     '计算机、软件工程相关专业', '参与高并发互联网业务的后端服务建设与持续优化。',
     '掌握 Java、Spring Boot、MySQL，具备良好的数据结构基础。',
     '负责接口设计、业务开发、自动化测试与线上问题分析。', TRUE,
     'PUBLISHED', 2, 1, 1, 1,
     DATE_SUB(@demo_now, INTERVAL 16 DAY),
     DATE_SUB(@demo_now, INTERVAL 15 DAY),
     DATE_ADD(@demo_now, INTERVAL 45 DAY),
     DATE_SUB(@demo_now, INTERVAL 18 DAY), @demo_now),
    (31202, 21201, '云原生研发工程师', 'CAMPUS_FULL_TIME', '深圳',
     '深圳市南山区科技园', 20000, 34000, 'FRESH_GRADUATE', 'BACHELOR',
     '计算机相关专业', '参与云平台控制面、容器调度和服务治理能力建设。',
     '熟悉 Linux、网络基础，了解 Kubernetes 或微服务架构。',
     '负责云平台模块研发、性能分析与稳定性提升。', FALSE,
     'PUBLISHED', 2, 1, 1, 1,
     DATE_SUB(@demo_now, INTERVAL 14 DAY),
     DATE_SUB(@demo_now, INTERVAL 13 DAY),
     DATE_ADD(@demo_now, INTERVAL 47 DAY),
     DATE_SUB(@demo_now, INTERVAL 16 DAY), @demo_now),
    (31203, 21201, '前端开发工程师', 'CAMPUS_FULL_TIME', '深圳',
     '深圳市南山区科技园', 17000, 28000, 'FRESH_GRADUATE', 'BACHELOR',
     '计算机或交互设计相关专业', '参与大型 Web 应用和跨端产品的体验建设。',
     '掌握 JavaScript、TypeScript、Vue 或 React。',
     '负责页面研发、组件沉淀、性能优化和工程质量建设。', FALSE,
     'PUBLISHED', 2, 1, 1, 1,
     DATE_SUB(@demo_now, INTERVAL 12 DAY),
     DATE_SUB(@demo_now, INTERVAL 11 DAY),
     DATE_ADD(@demo_now, INTERVAL 49 DAY),
     DATE_SUB(@demo_now, INTERVAL 14 DAY), @demo_now),
    (31204, 21202, 'Java 研发工程师', 'CAMPUS_FULL_TIME', '杭州',
     '杭州市余杭区西溪园区', 19000, 32000, 'FRESH_GRADUATE', 'BACHELOR',
     '计算机相关专业', '参与电商与企业服务核心系统的研发和演进。',
     'Java 基础扎实，熟悉数据库、缓存与分布式系统基础。',
     '承担需求分析、领域建模、编码测试及稳定性治理。', TRUE,
     'PUBLISHED', 2, 1, 1, 1,
     DATE_SUB(@demo_now, INTERVAL 15 DAY),
     DATE_SUB(@demo_now, INTERVAL 14 DAY),
     DATE_ADD(@demo_now, INTERVAL 46 DAY),
     DATE_SUB(@demo_now, INTERVAL 17 DAY), @demo_now),
    (31205, 21202, '数据研发工程师', 'CAMPUS_FULL_TIME', '杭州',
     '杭州市余杭区西溪园区', 19000, 33000, 'FRESH_GRADUATE', 'BACHELOR',
     '计算机、统计、数学相关专业', '建设数据仓库、实时计算与数据服务平台。',
     '掌握 SQL，了解 Spark、Flink 或数据仓库建模。',
     '负责数据链路开发、质量监控和业务数据服务。', FALSE,
     'PUBLISHED', 2, 1, 1, 1,
     DATE_SUB(@demo_now, INTERVAL 11 DAY),
     DATE_SUB(@demo_now, INTERVAL 10 DAY),
     DATE_ADD(@demo_now, INTERVAL 50 DAY),
     DATE_SUB(@demo_now, INTERVAL 13 DAY), @demo_now),
    (31206, 21202, '测试开发工程师', 'CAMPUS_FULL_TIME', '杭州',
     '杭州市余杭区西溪园区', 16000, 27000, 'FRESH_GRADUATE', 'BACHELOR',
     '计算机相关专业', '构建面向复杂业务的自动化测试和质量平台。',
     '具备编程能力，理解接口测试、数据库验证和持续集成。',
     '负责测试工具研发、质量分析和发布风险治理。', FALSE,
     'PUBLISHED', 2, 1, 1, 1,
     DATE_SUB(@demo_now, INTERVAL 9 DAY),
     DATE_SUB(@demo_now, INTERVAL 8 DAY),
     DATE_ADD(@demo_now, INTERVAL 52 DAY),
     DATE_SUB(@demo_now, INTERVAL 11 DAY), @demo_now),
    (31207, 21203, '大模型应用工程师', 'CAMPUS_FULL_TIME', '北京',
     '北京市海淀区知春路', 22000, 38000, 'FRESH_GRADUATE', 'MASTER',
     '计算机、人工智能相关专业', '研发大模型应用、智能体与多模态产品能力。',
     '理解 Transformer、RAG、Agent，具备 Python 或 Java 工程能力。',
     '负责模型接入、应用编排、评测体系和效果优化。', TRUE,
     'PUBLISHED', 2, 1, 1, 1,
     DATE_SUB(@demo_now, INTERVAL 13 DAY),
     DATE_SUB(@demo_now, INTERVAL 12 DAY),
     DATE_ADD(@demo_now, INTERVAL 48 DAY),
     DATE_SUB(@demo_now, INTERVAL 15 DAY), @demo_now),
    (31208, 21203, '推荐算法工程师', 'CAMPUS_FULL_TIME', '北京',
     '北京市海淀区知春路', 24000, 40000, 'FRESH_GRADUATE', 'MASTER',
     '计算机、数学相关专业', '参与推荐系统的召回、排序和用户建模。',
     '熟悉机器学习基础，具备算法实现和数据分析能力。',
     '负责算法实验、特征工程、在线评估与效果迭代。', FALSE,
     'PUBLISHED', 2, 1, 1, 1,
     DATE_SUB(@demo_now, INTERVAL 10 DAY),
     DATE_SUB(@demo_now, INTERVAL 9 DAY),
     DATE_ADD(@demo_now, INTERVAL 51 DAY),
     DATE_SUB(@demo_now, INTERVAL 12 DAY), @demo_now),
    (31209, 21203, '后端研发工程师', 'CAMPUS_FULL_TIME', '上海',
     '上海市杨浦区创智天地', 21000, 36000, 'FRESH_GRADUATE', 'BACHELOR',
     '计算机相关专业', '参与内容平台核心服务和高并发基础设施建设。',
     '至少熟悉 Java、Go、C++ 中一种语言，理解数据库与缓存。',
     '负责服务研发、容量治理、故障演练与性能优化。', TRUE,
     'PUBLISHED', 2, 1, 1, 1,
     DATE_SUB(@demo_now, INTERVAL 8 DAY),
     DATE_SUB(@demo_now, INTERVAL 7 DAY),
     DATE_ADD(@demo_now, INTERVAL 53 DAY),
     DATE_SUB(@demo_now, INTERVAL 10 DAY), @demo_now),
    (31210, 21204, '业务平台后端工程师', 'CAMPUS_FULL_TIME', '北京',
     '北京市朝阳区望京东路', 19000, 32000, 'FRESH_GRADUATE', 'BACHELOR',
     '计算机相关专业', '建设本地生活交易、履约与商家平台能力。',
     'Java 基础扎实，理解关系数据库、缓存和消息队列。',
     '负责业务建模、接口开发、监控告警与系统优化。', TRUE,
     'PUBLISHED', 2, 1, 1, 1,
     DATE_SUB(@demo_now, INTERVAL 12 DAY),
     DATE_SUB(@demo_now, INTERVAL 11 DAY),
     DATE_ADD(@demo_now, INTERVAL 49 DAY),
     DATE_SUB(@demo_now, INTERVAL 14 DAY), @demo_now),
    (31211, 21204, '数据分析师', 'CAMPUS_FULL_TIME', '上海',
     '上海市长宁区虹桥商务区', 16000, 26000, 'FRESH_GRADUATE', 'BACHELOR',
     '统计、数学、计算机相关专业', '通过数据分析支持产品与业务策略决策。',
     '熟练使用 SQL，具备统计分析和数据表达能力。',
     '负责指标体系、专题分析、实验评估和可视化报告。', FALSE,
     'PUBLISHED', 2, 1, 1, 1,
     DATE_SUB(@demo_now, INTERVAL 7 DAY),
     DATE_SUB(@demo_now, INTERVAL 6 DAY),
     DATE_ADD(@demo_now, INTERVAL 54 DAY),
     DATE_SUB(@demo_now, INTERVAL 9 DAY), @demo_now),
    (31212, 21204, '产品经理', 'CAMPUS_FULL_TIME', '北京',
     '北京市朝阳区望京东路', 15000, 25000, 'FRESH_GRADUATE', 'BACHELOR',
     '专业不限，理工科优先', '参与用户产品或商家产品的规划与迭代。',
     '具备用户洞察、逻辑分析、协作沟通和产品表达能力。',
     '负责需求调研、方案设计、项目推进和效果复盘。', FALSE,
     'PUBLISHED', 2, 1, 1, 1,
     DATE_SUB(@demo_now, INTERVAL 6 DAY),
     DATE_SUB(@demo_now, INTERVAL 5 DAY),
     DATE_ADD(@demo_now, INTERVAL 55 DAY),
     DATE_SUB(@demo_now, INTERVAL 8 DAY), @demo_now),
    (31213, 21205, '供应链研发工程师', 'CAMPUS_FULL_TIME', '北京',
     '北京市大兴区京东总部', 18000, 30000, 'FRESH_GRADUATE', 'BACHELOR',
     '计算机、物流工程相关专业', '参与智能供应链和履约系统的核心研发。',
     '掌握 Java、数据库与分布式系统基础。',
     '负责供应链服务开发、数据一致性和性能优化。', TRUE,
     'PUBLISHED', 2, 1, 1, 1,
     DATE_SUB(@demo_now, INTERVAL 10 DAY),
     DATE_SUB(@demo_now, INTERVAL 9 DAY),
     DATE_ADD(@demo_now, INTERVAL 51 DAY),
     DATE_SUB(@demo_now, INTERVAL 12 DAY), @demo_now),
    (31214, 21205, '数据库研发工程师', 'CAMPUS_FULL_TIME', '北京',
     '北京市大兴区京东总部', 21000, 35000, 'FRESH_GRADUATE', 'MASTER',
     '计算机相关专业', '参与数据库内核、云数据库和数据基础设施建设。',
     '理解操作系统、存储、事务和数据库原理。',
     '负责核心模块研发、性能评测和稳定性治理。', FALSE,
     'PUBLISHED', 2, 1, 1, 1,
     DATE_SUB(@demo_now, INTERVAL 8 DAY),
     DATE_SUB(@demo_now, INTERVAL 7 DAY),
     DATE_ADD(@demo_now, INTERVAL 53 DAY),
     DATE_SUB(@demo_now, INTERVAL 10 DAY), @demo_now),
    (31215, 21205, '前端研发工程师', 'CAMPUS_FULL_TIME', '北京',
     '北京市大兴区京东总部', 17000, 28000, 'FRESH_GRADUATE', 'BACHELOR',
     '计算机相关专业', '参与零售和供应链平台的前端研发。',
     '熟悉 TypeScript、Vue 或 React 及前端工程化。',
     '负责复杂页面、组件体系、性能与可访问性建设。', FALSE,
     'PUBLISHED', 2, 1, 1, 1,
     DATE_SUB(@demo_now, INTERVAL 5 DAY),
     DATE_SUB(@demo_now, INTERVAL 4 DAY),
     DATE_ADD(@demo_now, INTERVAL 56 DAY),
     DATE_SUB(@demo_now, INTERVAL 7 DAY), @demo_now),
    (31216, 21206, 'Android 开发工程师', 'CAMPUS_FULL_TIME', '北京',
     '北京市海淀区小米科技园', 18000, 30000, 'FRESH_GRADUATE', 'BACHELOR',
     '计算机相关专业', '参与手机系统与智能设备应用研发。',
     '熟悉 Kotlin 或 Java，理解 Android 组件与性能优化。',
     '负责移动端功能开发、体验优化和质量保障。', TRUE,
     'PUBLISHED', 2, 1, 1, 1,
     DATE_SUB(@demo_now, INTERVAL 9 DAY),
     DATE_SUB(@demo_now, INTERVAL 8 DAY),
     DATE_ADD(@demo_now, INTERVAL 52 DAY),
     DATE_SUB(@demo_now, INTERVAL 11 DAY), @demo_now),
    (31217, 21206, 'IoT 平台后端工程师', 'CAMPUS_FULL_TIME', '武汉',
     '武汉市东湖高新区小米园区', 16000, 27000, 'FRESH_GRADUATE', 'BACHELOR',
     '计算机、自动化相关专业', '参与 IoT 设备接入、消息与数据平台建设。',
     '熟悉 Java 或 Go，理解网络协议和高并发服务。',
     '负责设备云服务、数据链路和稳定性优化。', FALSE,
     'PUBLISHED', 2, 1, 1, 1,
     DATE_SUB(@demo_now, INTERVAL 7 DAY),
     DATE_SUB(@demo_now, INTERVAL 6 DAY),
     DATE_ADD(@demo_now, INTERVAL 54 DAY),
     DATE_SUB(@demo_now, INTERVAL 9 DAY), @demo_now),
    (31218, 21206, '视觉算法工程师', 'CAMPUS_FULL_TIME', '北京',
     '北京市海淀区小米科技园', 22000, 38000, 'FRESH_GRADUATE', 'MASTER',
     '计算机视觉、人工智能相关专业', '研发智能设备视觉感知与图像增强算法。',
     '熟悉深度学习、图像处理和模型训练部署。',
     '负责算法研发、数据闭环、端侧优化与效果评测。', FALSE,
     'PUBLISHED', 2, 1, 1, 1,
     DATE_SUB(@demo_now, INTERVAL 5 DAY),
     DATE_SUB(@demo_now, INTERVAL 4 DAY),
     DATE_ADD(@demo_now, INTERVAL 56 DAY),
     DATE_SUB(@demo_now, INTERVAL 7 DAY), @demo_now),
    (31219, 21207, '游戏服务端开发工程师', 'CAMPUS_FULL_TIME', '杭州',
     '杭州市滨江区网易园区', 19000, 32000, 'FRESH_GRADUATE', 'BACHELOR',
     '计算机相关专业', '参与在线游戏服务端和基础平台研发。',
     '掌握 C++、Java 或 Go，熟悉网络与数据结构。',
     '负责玩法服务、性能优化、工具链和线上稳定性。', TRUE,
     'PUBLISHED', 2, 1, 1, 1,
     DATE_SUB(@demo_now, INTERVAL 11 DAY),
     DATE_SUB(@demo_now, INTERVAL 10 DAY),
     DATE_ADD(@demo_now, INTERVAL 50 DAY),
     DATE_SUB(@demo_now, INTERVAL 13 DAY), @demo_now),
    (31220, 21207, '音乐产品研发工程师', 'CAMPUS_FULL_TIME', '杭州',
     '杭州市滨江区网易园区', 17000, 29000, 'FRESH_GRADUATE', 'BACHELOR',
     '计算机相关专业', '参与音乐社区、推荐和内容平台研发。',
     '掌握 Web 或服务端开发，关注产品体验与工程质量。',
     '负责产品功能开发、数据分析和持续体验优化。', FALSE,
     'PUBLISHED', 2, 1, 1, 1,
     DATE_SUB(@demo_now, INTERVAL 7 DAY),
     DATE_SUB(@demo_now, INTERVAL 6 DAY),
     DATE_ADD(@demo_now, INTERVAL 54 DAY),
     DATE_SUB(@demo_now, INTERVAL 9 DAY), @demo_now),
    (31221, 21207, '运维开发工程师', 'CAMPUS_FULL_TIME', '杭州',
     '杭州市滨江区网易园区', 16000, 28000, 'FRESH_GRADUATE', 'BACHELOR',
     '计算机相关专业', '建设自动化运维、监控和发布平台。',
     '熟悉 Linux、Python 或 Go，了解容器和监控体系。',
     '负责平台研发、容量管理、故障响应和效率提升。', FALSE,
     'PUBLISHED', 2, 1, 1, 1,
     DATE_SUB(@demo_now, INTERVAL 4 DAY),
     DATE_SUB(@demo_now, INTERVAL 3 DAY),
     DATE_ADD(@demo_now, INTERVAL 57 DAY),
     DATE_SUB(@demo_now, INTERVAL 6 DAY), @demo_now),
    (31222, 21208, '旅行平台后端工程师', 'CAMPUS_FULL_TIME', '上海',
     '上海市长宁区金钟路', 18000, 30000, 'FRESH_GRADUATE', 'BACHELOR',
     '计算机相关专业', '参与酒店、机票和度假业务平台研发。',
     '掌握 Java、数据库和分布式系统基础。',
     '负责交易服务、接口研发、数据一致性和性能优化。', TRUE,
     'PUBLISHED', 2, 1, 1, 1,
     DATE_SUB(@demo_now, INTERVAL 9 DAY),
     DATE_SUB(@demo_now, INTERVAL 8 DAY),
     DATE_ADD(@demo_now, INTERVAL 52 DAY),
     DATE_SUB(@demo_now, INTERVAL 11 DAY), @demo_now),
    (31223, 21208, '搜索推荐工程师', 'CAMPUS_FULL_TIME', '上海',
     '上海市长宁区金钟路', 21000, 35000, 'FRESH_GRADUATE', 'MASTER',
     '计算机、数学相关专业', '建设旅行搜索、排序与个性化推荐能力。',
     '具备机器学习、信息检索和数据处理基础。',
     '负责算法研发、实验评估和在线效果优化。', FALSE,
     'PUBLISHED', 2, 1, 1, 1,
     DATE_SUB(@demo_now, INTERVAL 6 DAY),
     DATE_SUB(@demo_now, INTERVAL 5 DAY),
     DATE_ADD(@demo_now, INTERVAL 55 DAY),
     DATE_SUB(@demo_now, INTERVAL 8 DAY), @demo_now),
    (31224, 21208, '交互设计师', 'CAMPUS_FULL_TIME', '上海',
     '上海市长宁区金钟路', 14000, 23000, 'FRESH_GRADUATE', 'BACHELOR',
     '设计相关专业', '参与旅行产品的信息架构与交互体验设计。',
     '熟悉设计工具，具备用户研究和交互表达能力。',
     '负责体验分析、原型设计、设计规范与效果复盘。', FALSE,
     'PUBLISHED', 2, 1, 1, 1,
     DATE_SUB(@demo_now, INTERVAL 3 DAY),
     DATE_SUB(@demo_now, INTERVAL 2 DAY),
     DATE_ADD(@demo_now, INTERVAL 58 DAY),
     DATE_SUB(@demo_now, INTERVAL 5 DAY), @demo_now),
    (31225, 21001, 'Java 后端开发工程师', 'CAMPUS_FULL_TIME', '上海',
     '上海市浦东新区演示路1号', 17000, 29000,
     'FRESH_GRADUATE', 'BACHELOR', '计算机相关专业',
     '负责校园招聘平台的后端服务、数据链路和业务稳定性建设。',
     '掌握 Java、Spring Boot、MySQL 与 Redis，理解接口和事务设计。',
     '参与需求分析、服务开发、数据验证、测试与问题排查。', TRUE,
     'PUBLISHED', 2, 1, 1, 1,
     DATE_SUB(@demo_now, INTERVAL 6 DAY),
     DATE_SUB(@demo_now, INTERVAL 5 DAY),
     DATE_ADD(@demo_now, INTERVAL 55 DAY),
     DATE_SUB(@demo_now, INTERVAL 8 DAY), @demo_now)
ON DUPLICATE KEY UPDATE
    company_id = VALUES(company_id),
    title = VALUES(title),
    employment_type = VALUES(employment_type),
    city = VALUES(city),
    address = VALUES(address),
    salary_min = VALUES(salary_min),
    salary_max = VALUES(salary_max),
    experience_level = VALUES(experience_level),
    education_level = VALUES(education_level),
    major_requirement = VALUES(major_requirement),
    description = VALUES(description),
    requirements = VALUES(requirements),
    responsibilities = VALUES(responsibilities),
    urgent = VALUES(urgent),
    lifecycle_status = 'PUBLISHED',
    expires_at = VALUES(expires_at),
    updated_at = @demo_now;

DELETE FROM job_position_tag WHERE job_id BETWEEN 31201 AND 31225;

INSERT INTO job_position_tag (
    job_id, normalized_value, display_value, sort_order
) VALUES
    (31201, 'java', 'Java', 0), (31201, 'spring boot', 'Spring Boot', 1),
    (31201, 'mysql', 'MySQL', 2), (31202, 'kubernetes', 'Kubernetes', 0),
    (31202, '云原生', '云原生', 1), (31203, 'typescript', 'TypeScript', 0),
    (31203, 'vue', 'Vue', 1), (31204, 'java', 'Java', 0),
    (31204, '分布式系统', '分布式系统', 1), (31205, 'sql', 'SQL', 0),
    (31205, 'flink', 'Flink', 1), (31206, '自动化测试', '自动化测试', 0),
    (31206, 'ci/cd', 'CI/CD', 1), (31207, '大模型', '大模型', 0),
    (31207, 'rag', 'RAG', 1), (31207, 'agent', 'Agent', 2),
    (31208, '推荐系统', '推荐系统', 0), (31209, '后端开发', '后端开发', 0),
    (31209, 'go', 'Go', 1), (31210, 'java', 'Java', 0),
    (31210, '微服务', '微服务', 1), (31211, 'sql', 'SQL', 0),
    (31211, '数据分析', '数据分析', 1), (31212, '产品设计', '产品设计', 0),
    (31213, 'java', 'Java', 0), (31213, '供应链', '供应链', 1),
    (31214, '数据库', '数据库', 0), (31215, 'react', 'React', 0),
    (31216, 'android', 'Android', 0), (31216, 'kotlin', 'Kotlin', 1),
    (31217, 'iot', 'IoT', 0), (31217, 'java', 'Java', 1),
    (31218, '计算机视觉', '计算机视觉', 0), (31219, 'c++', 'C++', 0),
    (31220, 'web', 'Web', 0), (31221, 'devops', 'DevOps', 0),
    (31221, 'linux', 'Linux', 1), (31222, 'java', 'Java', 0),
    (31222, 'mysql', 'MySQL', 1), (31223, '搜索', '搜索', 0),
    (31223, '推荐', '推荐', 1), (31224, '交互设计', '交互设计', 0),
    (31225, 'java', 'Java', 0), (31225, 'spring boot', 'Spring Boot', 1),
    (31225, 'mysql', 'MySQL', 2), (31225, 'redis', 'Redis', 3)
ON DUPLICATE KEY UPDATE
    display_value = VALUES(display_value),
    sort_order = VALUES(sort_order);

-- Three resumes for the main applicant.
INSERT INTO applicant_resume (
    id, applicant_id, title, description, status, is_default, template_code,
    name, phone, email, target_position, completeness, version,
    created_at, updated_at
) VALUES
    (12001, 1200, 'Java 后端开发简历',
     '突出 Spring Boot、MySQL、Redis 与完整业务项目经验。',
     'ACTIVE', TRUE, 'BUSINESS_01', '李瑜川', '13800001200',
     'liyuchuan.local@example.test', 'Java 后端开发工程师', 96, 0,
     DATE_SUB(@demo_now, INTERVAL 80 DAY), @demo_now),
    (12002, 1200, 'AI 应用与 RAG 方向简历',
     '突出大模型接入、RAG、向量检索和智能体工程实践。',
     'ACTIVE', FALSE, 'CREATIVE_01', '李瑜川', '13800001200',
     'liyuchuan.local@example.test', '大模型应用工程师', 92, 0,
     DATE_SUB(@demo_now, INTERVAL 50 DAY), @demo_now),
    (12003, 1200, '数据平台方向简历',
     '用于测试草稿编辑、预览和状态流转。',
     'DRAFT', FALSE, 'BASIC_01', '李瑜川', '13800001200',
     'liyuchuan.local@example.test', '数据研发工程师', 78, 0,
     DATE_SUB(@demo_now, INTERVAL 20 DAY), @demo_now)
ON DUPLICATE KEY UPDATE
    title = VALUES(title),
    description = VALUES(description),
    status = VALUES(status),
    is_default = VALUES(is_default),
    template_code = VALUES(template_code),
    name = VALUES(name),
    phone = VALUES(phone),
    email = VALUES(email),
    target_position = VALUES(target_position),
    completeness = VALUES(completeness),
    updated_at = @demo_now;

INSERT INTO resume_education (
    id, resume_id, school_name, major_name, degree, start_month, end_month,
    is_current, description, sort_order
) VALUES
    (12101, 12001, '华南理工大学', '计算机科学与技术', '本科',
     '2022-09', '2026-06', FALSE,
     '主修数据结构、操作系统、数据库、计算机网络和软件工程。', 0),
    (12102, 12002, '华南理工大学', '计算机科学与技术', '本科',
     '2022-09', '2026-06', FALSE,
     '关注机器学习、自然语言处理与大模型应用工程。', 0),
    (12103, 12003, '华南理工大学', '计算机科学与技术', '本科',
     '2022-09', '2026-06', FALSE,
     '完成数据库系统、分布式计算和数据分析课程项目。', 0)
ON DUPLICATE KEY UPDATE
    description = VALUES(description),
    sort_order = VALUES(sort_order);

INSERT INTO resume_experience (
    id, resume_id, company_name, position, employment_type,
    start_month, end_month, is_current, description, sort_order
) VALUES
    (12201, 12001, '校园招聘智能平台', '后端负责人', 'PROJECT',
     '2025-03', NULL, TRUE,
     '使用 Spring Boot、MySQL、Redis 和 Vue 完成三端招聘平台，负责领域建模、权限、投递状态机、AI 能力与持久化验证。',
     0),
    (12202, 12001, '本地软件研发团队', 'Java 开发实习生', 'INTERNSHIP',
     '2024-07', '2024-12', FALSE,
     '参与业务接口、数据查询和自动化测试开发，完成慢查询分析与缓存优化。',
     1),
    (12203, 12002, '校园招聘智能平台', 'AI 应用开发', 'PROJECT',
     '2025-08', NULL, TRUE,
     '接入阿里百炼与火山方舟模型，完成简历诊断、多模型切换、超时重试和真实数据库验证。',
     0),
    (12204, 12003, '数据分析课程项目', '数据开发', 'PROJECT',
     '2025-02', '2025-06', FALSE,
     '完成数据清洗、指标建模、SQL 分析和可视化结果交付。',
     0)
ON DUPLICATE KEY UPDATE
    company_name = VALUES(company_name),
    position = VALUES(position),
    employment_type = VALUES(employment_type),
    start_month = VALUES(start_month),
    end_month = VALUES(end_month),
    is_current = VALUES(is_current),
    description = VALUES(description),
    sort_order = VALUES(sort_order);

INSERT INTO resume_skill (
    id, resume_id, skill_name, sort_order
) VALUES
    (12301, 12001, 'Java', 0), (12302, 12001, 'Spring Boot', 1),
    (12303, 12001, 'MySQL', 2), (12304, 12001, 'Redis', 3),
    (12305, 12001, 'Vue 3', 4), (12306, 12001, 'Docker', 5),
    (12311, 12002, 'Java', 0), (12312, 12002, 'LLM API', 1),
    (12313, 12002, 'RAG', 2), (12314, 12002, 'Embedding', 3),
    (12315, 12002, 'Prompt Engineering', 4),
    (12321, 12003, 'SQL', 0), (12322, 12003, 'Python', 1),
    (12323, 12003, 'Flink', 2), (12324, 12003, '数据建模', 3)
ON DUPLICATE KEY UPDATE
    skill_name = VALUES(skill_name),
    sort_order = VALUES(sort_order);

-- Applications cover the main lifecycle states for dashboard and detail tests.
INSERT INTO job_application (
    id, applicant_id, company_id, job_id, source_resume_id,
    source_resume_version, job_content_version,
    job_title_snapshot, company_name_snapshot, status, version,
    idempotency_key, submission_request_hash,
    submitted_at, updated_at, terminal_at
)
SELECT 42201, 1200, 21201, 31201, 12001, 0, 1,
       'Java 后端开发工程师', '腾讯科技', 'SUBMITTED', 0,
       'rich-demo-app-42201',
       SHA2('{"jobId":31201,"resumeId":12001}', 256),
       DATE_SUB(@demo_now, INTERVAL 2 DAY),
       DATE_SUB(@demo_now, INTERVAL 2 DAY), NULL
WHERE NOT EXISTS (SELECT 1 FROM job_application WHERE id = 42201);

INSERT INTO job_application (
    id, applicant_id, company_id, job_id, source_resume_id,
    source_resume_version, job_content_version,
    job_title_snapshot, company_name_snapshot, status, version,
    idempotency_key, submission_request_hash,
    submitted_at, updated_at, terminal_at
)
SELECT 42202, 1200, 21202, 31204, 12001, 0, 1,
       'Java 研发工程师', '阿里巴巴', 'SCREENING', 1,
       'rich-demo-app-42202',
       SHA2('{"jobId":31204,"resumeId":12001}', 256),
       DATE_SUB(@demo_now, INTERVAL 8 DAY),
       DATE_SUB(@demo_now, INTERVAL 6 DAY), NULL
WHERE NOT EXISTS (SELECT 1 FROM job_application WHERE id = 42202);

INSERT INTO job_application (
    id, applicant_id, company_id, job_id, source_resume_id,
    source_resume_version, job_content_version,
    job_title_snapshot, company_name_snapshot, status, version,
    idempotency_key, submission_request_hash,
    submitted_at, updated_at, terminal_at
)
SELECT 42203, 1200, 21203, 31207, 12002, 0, 1,
       '大模型应用工程师', '字节跳动', 'INTERVIEW', 2,
       'rich-demo-app-42203',
       SHA2('{"jobId":31207,"resumeId":12002}', 256),
       DATE_SUB(@demo_now, INTERVAL 14 DAY),
       DATE_SUB(@demo_now, INTERVAL 4 DAY), NULL
WHERE NOT EXISTS (SELECT 1 FROM job_application WHERE id = 42203);

INSERT INTO job_application (
    id, applicant_id, company_id, job_id, source_resume_id,
    source_resume_version, job_content_version,
    job_title_snapshot, company_name_snapshot, status, version,
    idempotency_key, submission_request_hash,
    submitted_at, updated_at, terminal_at
)
SELECT 42204, 1200, 21205, 31213, 12001, 0, 1,
       '供应链研发工程师', '京东科技', 'OFFER', 3,
       'rich-demo-app-42204',
       SHA2('{"jobId":31213,"resumeId":12001}', 256),
       DATE_SUB(@demo_now, INTERVAL 25 DAY),
       DATE_SUB(@demo_now, INTERVAL 3 DAY), NULL
WHERE NOT EXISTS (SELECT 1 FROM job_application WHERE id = 42204);

INSERT INTO job_application (
    id, applicant_id, company_id, job_id, source_resume_id,
    source_resume_version, job_content_version,
    job_title_snapshot, company_name_snapshot, status, version,
    idempotency_key, submission_request_hash,
    submitted_at, updated_at, terminal_at
)
SELECT 42205, 1200, 21206, 31217, 12001, 0, 1,
       'IoT 平台后端工程师', '小米科技', 'REJECTED', 2,
       'rich-demo-app-42205',
       SHA2('{"jobId":31217,"resumeId":12001}', 256),
       DATE_SUB(@demo_now, INTERVAL 30 DAY),
       DATE_SUB(@demo_now, INTERVAL 15 DAY),
       DATE_SUB(@demo_now, INTERVAL 15 DAY)
WHERE NOT EXISTS (SELECT 1 FROM job_application WHERE id = 42205);

INSERT INTO job_application (
    id, applicant_id, company_id, job_id, source_resume_id,
    source_resume_version, job_content_version,
    job_title_snapshot, company_name_snapshot, status, version,
    idempotency_key, submission_request_hash,
    submitted_at, updated_at, terminal_at
)
SELECT 42206, 1200, 21001, 31225, 12001, 0, 1,
       'Java 后端开发工程师', '星途人才科技', 'SUBMITTED', 0,
       'rich-demo-app-42206',
       SHA2('{"jobId":31225,"resumeId":12001}', 256),
       DATE_SUB(@demo_now, INTERVAL 1 DAY),
       DATE_SUB(@demo_now, INTERVAL 1 DAY), NULL
WHERE NOT EXISTS (SELECT 1 FROM job_application WHERE id = 42206);

SET @rich_java_resume_snapshot = JSON_OBJECT(
    'title', 'Java 后端开发简历',
    'description', '突出 Spring Boot、MySQL、Redis 与完整业务项目经验。',
    'templateCode', 'BUSINESS_01',
    'name', '李瑜川',
    'phone', '13800001200',
    'email', 'liyuchuan.local@example.test',
    'targetPosition', 'Java 后端开发工程师',
    'avatarUrl', NULL,
    'completeness', 96,
    'education', JSON_ARRAY(JSON_OBJECT(
        'id', 12101,
        'schoolName', '华南理工大学',
        'majorName', '计算机科学与技术',
        'degree', '本科',
        'startMonth', '2022-09',
        'endMonth', '2026-06',
        'current', FALSE,
        'description', '主修数据结构、操作系统、数据库、计算机网络和软件工程。',
        'sortOrder', 0
    )),
    'experiences', JSON_ARRAY(
        JSON_OBJECT(
            'id', 12201,
            'companyName', '校园招聘智能平台',
            'position', '后端负责人',
            'employmentType', 'PROJECT',
            'startMonth', '2025-03',
            'endMonth', NULL,
            'current', TRUE,
            'description', '使用 Spring Boot、MySQL、Redis 和 Vue 完成三端招聘平台，负责领域建模、权限、投递状态机、AI 能力与持久化验证。',
            'sortOrder', 0
        ),
        JSON_OBJECT(
            'id', 12202,
            'companyName', '本地软件研发团队',
            'position', 'Java 开发实习生',
            'employmentType', 'INTERNSHIP',
            'startMonth', '2024-07',
            'endMonth', '2024-12',
            'current', FALSE,
            'description', '参与业务接口、数据查询和自动化测试开发，完成慢查询分析与缓存优化。',
            'sortOrder', 1
        )
    ),
    'skills', JSON_ARRAY(
        JSON_OBJECT('id', 12301, 'name', 'Java', 'sortOrder', 0),
        JSON_OBJECT('id', 12302, 'name', 'Spring Boot', 'sortOrder', 1),
        JSON_OBJECT('id', 12303, 'name', 'MySQL', 'sortOrder', 2),
        JSON_OBJECT('id', 12304, 'name', 'Redis', 'sortOrder', 3),
        JSON_OBJECT('id', 12305, 'name', 'Vue 3', 'sortOrder', 4),
        JSON_OBJECT('id', 12306, 'name', 'Docker', 'sortOrder', 5)
    )
);

SET @rich_ai_resume_snapshot = JSON_OBJECT(
    'title', 'AI 应用与 RAG 方向简历',
    'description', '突出大模型接入、RAG、向量检索和智能体工程实践。',
    'templateCode', 'CREATIVE_01',
    'name', '李瑜川',
    'phone', '13800001200',
    'email', 'liyuchuan.local@example.test',
    'targetPosition', '大模型应用工程师',
    'avatarUrl', NULL,
    'completeness', 92,
    'education', JSON_ARRAY(JSON_OBJECT(
        'id', 12102,
        'schoolName', '华南理工大学',
        'majorName', '计算机科学与技术',
        'degree', '本科',
        'startMonth', '2022-09',
        'endMonth', '2026-06',
        'current', FALSE,
        'description', '关注机器学习、自然语言处理与大模型应用工程。',
        'sortOrder', 0
    )),
    'experiences', JSON_ARRAY(JSON_OBJECT(
        'id', 12203,
        'companyName', '校园招聘智能平台',
        'position', 'AI 应用开发',
        'employmentType', 'PROJECT',
        'startMonth', '2025-08',
        'endMonth', NULL,
        'current', TRUE,
        'description', '接入阿里百炼与火山方舟模型，完成简历诊断、多模型切换、超时重试和真实数据库验证。',
        'sortOrder', 0
    )),
    'skills', JSON_ARRAY(
        JSON_OBJECT('id', 12311, 'name', 'Java', 'sortOrder', 0),
        JSON_OBJECT('id', 12312, 'name', 'LLM API', 'sortOrder', 1),
        JSON_OBJECT('id', 12313, 'name', 'RAG', 'sortOrder', 2),
        JSON_OBJECT('id', 12314, 'name', 'Embedding', 'sortOrder', 3),
        JSON_OBJECT('id', 12315, 'name', 'Prompt Engineering', 'sortOrder', 4)
    )
);

INSERT INTO application_resume_snapshot (
    application_id, schema_version, resume_title, template_code,
    applicant_name, phone, email, target_position, completeness,
    snapshot_json, content_hash, created_at
)
SELECT app_id, 1,
       IF(app_id = 42203, 'AI 应用与 RAG 方向简历', 'Java 后端开发简历'),
       IF(app_id = 42203, 'CREATIVE_01', 'BUSINESS_01'),
       '李瑜川', '13800001200', 'liyuchuan.local@example.test',
       IF(app_id = 42203, '大模型应用工程师', 'Java 后端开发工程师'),
       IF(app_id = 42203, 92, 96),
       IF(app_id = 42203, @rich_ai_resume_snapshot, @rich_java_resume_snapshot),
       SHA2(CAST(
           IF(app_id = 42203, @rich_ai_resume_snapshot, @rich_java_resume_snapshot)
           AS CHAR CHARACTER SET utf8mb4
       ), 256),
       created_at
FROM (
    SELECT 42201 app_id, DATE_SUB(@demo_now, INTERVAL 2 DAY) created_at
    UNION ALL SELECT 42202, DATE_SUB(@demo_now, INTERVAL 8 DAY)
    UNION ALL SELECT 42203, DATE_SUB(@demo_now, INTERVAL 14 DAY)
    UNION ALL SELECT 42204, DATE_SUB(@demo_now, INTERVAL 25 DAY)
    UNION ALL SELECT 42205, DATE_SUB(@demo_now, INTERVAL 30 DAY)
    UNION ALL SELECT 42206, DATE_SUB(@demo_now, INTERVAL 1 DAY)
) seed
WHERE NOT EXISTS (
    SELECT 1 FROM application_resume_snapshot snapshot
    WHERE snapshot.application_id = seed.app_id
);

INSERT INTO application_event_record (
    id, application_id, action, before_status, after_status,
    before_version, after_version, principal_type, principal_id,
    reason, occurred_at, trace_id
)
SELECT *
FROM (
    SELECT 42401, 42201, 'SUBMIT', NULL, 'SUBMITTED', NULL, 0,
           'USER', 1200, NULL, DATE_SUB(@demo_now, INTERVAL 2 DAY),
           'rich-demo-42201-submit'
    UNION ALL
    SELECT 42402, 42202, 'SUBMIT', NULL, 'SUBMITTED', NULL, 0,
           'USER', 1200, NULL, DATE_SUB(@demo_now, INTERVAL 8 DAY),
           'rich-demo-42202-submit'
    UNION ALL
    SELECT 42403, 42202, 'START_SCREENING', 'SUBMITTED', 'SCREENING', 0, 1,
           'ENTERPRISE', 20202, NULL, DATE_SUB(@demo_now, INTERVAL 6 DAY),
           'rich-demo-42202-screen'
    UNION ALL
    SELECT 42404, 42203, 'SUBMIT', NULL, 'SUBMITTED', NULL, 0,
           'USER', 1200, NULL, DATE_SUB(@demo_now, INTERVAL 14 DAY),
           'rich-demo-42203-submit'
    UNION ALL
    SELECT 42405, 42203, 'START_SCREENING', 'SUBMITTED', 'SCREENING', 0, 1,
           'ENTERPRISE', 20203, NULL, DATE_SUB(@demo_now, INTERVAL 10 DAY),
           'rich-demo-42203-screen'
    UNION ALL
    SELECT 42406, 42203, 'ENTER_INTERVIEW', 'SCREENING', 'INTERVIEW', 1, 2,
           'ENTERPRISE', 20203, NULL, DATE_SUB(@demo_now, INTERVAL 4 DAY),
           'rich-demo-42203-interview'
    UNION ALL
    SELECT 42407, 42204, 'SUBMIT', NULL, 'SUBMITTED', NULL, 0,
           'USER', 1200, NULL, DATE_SUB(@demo_now, INTERVAL 25 DAY),
           'rich-demo-42204-submit'
    UNION ALL
    SELECT 42408, 42204, 'START_SCREENING', 'SUBMITTED', 'SCREENING', 0, 1,
           'ENTERPRISE', 20205, NULL, DATE_SUB(@demo_now, INTERVAL 20 DAY),
           'rich-demo-42204-screen'
    UNION ALL
    SELECT 42409, 42204, 'ENTER_INTERVIEW', 'SCREENING', 'INTERVIEW', 1, 2,
           'ENTERPRISE', 20205, NULL, DATE_SUB(@demo_now, INTERVAL 12 DAY),
           'rich-demo-42204-interview'
    UNION ALL
    SELECT 42410, 42204, 'MAKE_OFFER', 'INTERVIEW', 'OFFER', 2, 3,
           'ENTERPRISE', 20205, NULL, DATE_SUB(@demo_now, INTERVAL 3 DAY),
           'rich-demo-42204-offer'
    UNION ALL
    SELECT 42411, 42205, 'SUBMIT', NULL, 'SUBMITTED', NULL, 0,
           'USER', 1200, NULL, DATE_SUB(@demo_now, INTERVAL 30 DAY),
           'rich-demo-42205-submit'
    UNION ALL
    SELECT 42412, 42205, 'START_SCREENING', 'SUBMITTED', 'SCREENING', 0, 1,
           'ENTERPRISE', 20206, NULL, DATE_SUB(@demo_now, INTERVAL 22 DAY),
           'rich-demo-42205-screen'
    UNION ALL
    SELECT 42413, 42205, 'REJECT', 'SCREENING', 'REJECTED', 1, 2,
           'ENTERPRISE', 20206, '当前岗位匹配度不足，建议继续关注后续校招职位。',
           DATE_SUB(@demo_now, INTERVAL 15 DAY), 'rich-demo-42205-reject'
    UNION ALL
    SELECT 42901, 42206, 'SUBMIT', NULL, 'SUBMITTED', NULL, 0,
           'USER', 1200, NULL, DATE_SUB(@demo_now, INTERVAL 1 DAY),
           'rich-demo-42206-submit'
) seed (
    id, application_id, action, before_status, after_status,
    before_version, after_version, principal_type, principal_id,
    reason, occurred_at, trace_id
)
WHERE NOT EXISTS (
    SELECT 1 FROM application_event_record event
    WHERE event.id = seed.id
);

INSERT INTO applicant_job_collection (
    applicant_id, job_id, active, created_at, updated_at
) VALUES
    (1200, 31202, TRUE, DATE_SUB(@demo_now, INTERVAL 6 DAY), @demo_now),
    (1200, 31204, TRUE, DATE_SUB(@demo_now, INTERVAL 5 DAY), @demo_now),
    (1200, 31209, TRUE, DATE_SUB(@demo_now, INTERVAL 4 DAY), @demo_now),
    (1200, 31214, TRUE, DATE_SUB(@demo_now, INTERVAL 3 DAY), @demo_now),
    (1200, 31222, TRUE, DATE_SUB(@demo_now, INTERVAL 2 DAY), @demo_now)
ON DUPLICATE KEY UPDATE
    active = TRUE,
    updated_at = @demo_now;

INSERT INTO applicant_company_follow (
    applicant_id, company_id, active, created_at, updated_at
) VALUES
    (1200, 21201, TRUE, DATE_SUB(@demo_now, INTERVAL 8 DAY), @demo_now),
    (1200, 21202, TRUE, DATE_SUB(@demo_now, INTERVAL 7 DAY), @demo_now),
    (1200, 21203, TRUE, DATE_SUB(@demo_now, INTERVAL 6 DAY), @demo_now),
    (1200, 21208, TRUE, DATE_SUB(@demo_now, INTERVAL 3 DAY), @demo_now)
ON DUPLICATE KEY UPDATE
    active = TRUE,
    updated_at = @demo_now;

INSERT INTO interview_schedule (
    id, application_id, applicant_id, company_id, job_id,
    round_no, method, scheduled_start_at, duration_minutes,
    location_details, enterprise_note, status, applicant_response,
    version, created_at, updated_at
)
SELECT 51201, 42203, 1200, 21203, 31207, 1, 'ONLINE',
       DATE_ADD(@demo_now, INTERVAL 2 DAY), 60,
       '飞书视频会议，链接将在面试前发送',
       '请准备项目架构与大模型应用实践介绍。',
       'SCHEDULED', 'CONFIRMED', 0,
       DATE_SUB(@demo_now, INTERVAL 4 DAY), @demo_now
WHERE NOT EXISTS (SELECT 1 FROM interview_schedule WHERE id = 51201);

INSERT INTO notification (
    id, recipient_type, recipient_id, category, type,
    source_type, source_id, source_version, dedupe_key,
    title, content, action_kind, action_resource_id,
    read_at, created_at
)
SELECT *
FROM (
    SELECT 53201, 'USER', 1200, 'APPLICATION', 'APPLICATION_SCREENING',
           'APPLICATION_EVENT', 42403, 1, SHA2('rich-notice-53201', 256),
           '简历进入筛选', '阿里巴巴的 Java 研发工程师正在筛选你的简历。',
           'APPLICATION_DETAIL', 42202, NULL,
           DATE_SUB(@demo_now, INTERVAL 6 DAY)
    UNION ALL
    SELECT 53202, 'USER', 1200, 'APPLICATION', 'APPLICATION_INTERVIEW_STAGE',
           'APPLICATION_EVENT', 42406, 2, SHA2('rich-notice-53202', 256),
           '进入面试阶段', '字节跳动的大模型应用工程师已进入面试阶段。',
           'APPLICATION_DETAIL', 42203, NULL,
           DATE_SUB(@demo_now, INTERVAL 4 DAY)
    UNION ALL
    SELECT 53203, 'USER', 1200, 'APPLICATION', 'APPLICATION_OFFER',
           'APPLICATION_EVENT', 42410, 3, SHA2('rich-notice-53203', 256),
           '收到 Offer', '京东科技已向你发出供应链研发工程师 Offer。',
           'APPLICATION_DETAIL', 42204, NULL,
           DATE_SUB(@demo_now, INTERVAL 3 DAY)
    UNION ALL
    SELECT 53204, 'USER', 1200, 'APPLICATION', 'APPLICATION_REJECTED',
           'APPLICATION_EVENT', 42413, 2, SHA2('rich-notice-53204', 256),
           '投递状态更新', '小米科技的 IoT 平台后端工程师投递状态已更新。',
           'APPLICATION_DETAIL', 42205,
           DATE_SUB(@demo_now, INTERVAL 10 DAY),
           DATE_SUB(@demo_now, INTERVAL 15 DAY)
    UNION ALL
    SELECT 53901, 'ENTERPRISE', 2001, 'APPLICATION', 'NEW_APPLICATION',
           'APPLICATION_EVENT', 42901, 0, SHA2('rich-notice-53901', 256),
           '收到新投递', '收到一份“Java 后端开发工程师”的新投递。',
           'APPLICATION_DETAIL', 42206, NULL,
           DATE_SUB(@demo_now, INTERVAL 1 DAY)
) seed (
    id, recipient_type, recipient_id, category, type,
    source_type, source_id, source_version, dedupe_key,
    title, content, action_kind, action_resource_id,
    read_at, created_at
)
WHERE NOT EXISTS (
    SELECT 1 FROM notification notice WHERE notice.id = seed.id
);

-- Public portal reference data.
INSERT INTO public_school (id, name, type, location, sort_order) VALUES
    (101, '清华大学', '综合类', '北京', 1),
    (102, '北京大学', '综合类', '北京', 2),
    (103, '浙江大学', '综合类', '杭州', 3),
    (104, '上海交通大学', '综合类', '上海', 4),
    (105, '复旦大学', '综合类', '上海', 5),
    (106, '南京大学', '综合类', '南京', 6),
    (107, '中国科学技术大学', '理工类', '合肥', 7),
    (108, '华中科技大学', '综合类', '武汉', 8),
    (109, '武汉大学', '综合类', '武汉', 9),
    (110, '华南理工大学', '理工类', '广州', 10),
    (111, '电子科技大学', '理工类', '成都', 11),
    (112, '西安电子科技大学', '理工类', '西安', 12)
ON DUPLICATE KEY UPDATE
    name = VALUES(name),
    type = VALUES(type),
    location = VALUES(location),
    sort_order = VALUES(sort_order);

INSERT INTO public_major (id, name, category, sort_order) VALUES
    (101, '计算机科学与技术', '工学', 1),
    (102, '软件工程', '工学', 2),
    (103, '人工智能', '工学', 3),
    (104, '数据科学与大数据技术', '工学', 4),
    (105, '网络空间安全', '工学', 5),
    (106, '电子信息工程', '工学', 6),
    (107, '自动化', '工学', 7),
    (108, '信息管理与信息系统', '管理学', 1),
    (109, '工商管理', '管理学', 2),
    (110, '市场营销', '管理学', 3),
    (111, '统计学', '理学', 1),
    (112, '数学与应用数学', '理学', 2),
    (113, '应用心理学', '理学', 3),
    (114, '视觉传达设计', '艺术学', 1),
    (115, '工业设计', '工学', 8)
ON DUPLICATE KEY UPDATE
    name = VALUES(name),
    category = VALUES(category),
    sort_order = VALUES(sort_order);

INSERT INTO school_blessing (id, content) VALUES
    (101, '愿你的每一次投递都有准备，每一次面试都有收获。'),
    (102, '保持好奇，持续学习，在真实项目中积累自己的答案。'),
    (103, '不必急于定义终点，先把眼前的每一步走扎实。'),
    (104, '愿你找到值得长期投入的方向，也拥有选择的勇气。'),
    (105, '把项目讲清楚，把思考留下来，机会会看见你的成长。')
ON DUPLICATE KEY UPDATE content = VALUES(content);

INSERT INTO success_testimonial (
    id, avatar, name, title, text, sort_order
) VALUES
    (101, '🎓', '林同学', '2026 届软件工程毕业生',
     '通过投递看板梳理进度后，我能更从容地准备每一轮面试。', 1),
    (102, '💻', '周同学', 'Java 后端开发工程师',
     '在线简历和项目复盘帮助我把技术经历讲得更完整。', 2),
    (103, '📊', '陈同学', '数据研发工程师',
     '职位筛选和收藏功能让我能持续跟踪真正匹配的岗位。', 3),
    (104, '🤖', '许同学', 'AI 应用工程师',
     'AI 简历诊断给出了具体修改方向，节省了很多重复检查。', 4),
    (105, '🎨', '唐同学', '产品设计师',
     '不同简历模板让我可以针对岗位突出不同的项目重点。', 5),
    (106, '🚀', '吴同学', '测试开发工程师',
     '从投递到面试安排都集中在一个工作台，状态非常清晰。', 6)
ON DUPLICATE KEY UPDATE
    avatar = VALUES(avatar),
    name = VALUES(name),
    title = VALUES(title),
    text = VALUES(text),
    sort_order = VALUES(sort_order);

INSERT INTO community_post (
    id, author_id, category_id, title, summary, tags, content,
    status, view_count, like_count, comment_count, favorite_count,
    is_hot, is_featured, published_at, created_at, updated_at
) VALUES
    (12001, 1200, 1, 'Java 后端校招项目应该怎么讲',
     '从业务闭环、技术难点和验证证据三个角度组织项目介绍。',
     'Java,Spring Boot,校招',
     '面试中介绍项目时，不要只罗列技术栈。可以先说明业务目标，再讲最关键的领域模型、数据一致性和性能问题，最后补充测试与线上验证结果。',
     'PUBLISHED', 128, 0, 0, 0, TRUE, TRUE,
     DATE_SUB(@demo_now, INTERVAL 8 DAY),
     DATE_SUB(@demo_now, INTERVAL 8 DAY), @demo_now),
    (12002, 1200, 2, '一次完整的简历优化记录',
     '记录从内容取舍到量化成果表达的修改过程。',
     '简历,求职复盘',
     '我把每段经历都改成了问题、行动和结果的结构，删除重复描述，并把能够验证的接口数量、测试结果和性能数据保留下来。',
     'PUBLISHED', 96, 0, 0, 0, FALSE, TRUE,
     DATE_SUB(@demo_now, INTERVAL 7 DAY),
     DATE_SUB(@demo_now, INTERVAL 7 DAY), @demo_now),
    (12003, 1200, 3, '大模型应用岗位准备清单',
     'RAG、Embedding、Agent 与工程能力的准备重点。',
     'LLM,RAG,Agent',
     '除了理解模型基础，还要能说明数据清洗、分块、向量检索、召回评估、提示词管理、工具调用、权限边界和失败降级。',
     'PUBLISHED', 156, 0, 0, 0, TRUE, FALSE,
     DATE_SUB(@demo_now, INTERVAL 6 DAY),
     DATE_SUB(@demo_now, INTERVAL 6 DAY), @demo_now),
    (12004, 1200, 4, '数据库面试常见追问整理',
     '索引、事务、锁与慢查询分析的回答思路。',
     'MySQL,数据库,面试',
     '回答数据库问题时可以结合真实 SQL、执行计划和业务并发场景，不要只背定义。重点说明为什么选择某个索引以及如何验证效果。',
     'PUBLISHED', 88, 0, 0, 0, FALSE, FALSE,
     DATE_SUB(@demo_now, INTERVAL 5 DAY),
     DATE_SUB(@demo_now, INTERVAL 5 DAY), @demo_now),
    (12005, 1200, 1, '我的第一轮技术面试复盘',
     '哪些问题答得不够具体，以及下一次如何改进。',
     '面试,复盘,后端',
     '这次最大的问题是项目细节不够连贯。复盘后我重新画了核心流程，整理了异常路径、数据库约束和关键测试数据。',
     'PUBLISHED', 73, 0, 0, 0, FALSE, FALSE,
     DATE_SUB(@demo_now, INTERVAL 4 DAY),
     DATE_SUB(@demo_now, INTERVAL 4 DAY), @demo_now),
    (12006, 1200, 5, '校招投递如何做时间管理',
     '用固定节奏维护职位、投递、面试和复盘。',
     '校招,时间管理',
     '每天集中处理新增职位，每周复盘投递转化。面试前只关注目标岗位需要的项目和基础知识，避免没有重点地重复刷题。',
     'PUBLISHED', 64, 0, 0, 0, FALSE, FALSE,
     DATE_SUB(@demo_now, INTERVAL 3 DAY),
     DATE_SUB(@demo_now, INTERVAL 3 DAY), @demo_now),
    (12007, 1200, 2, '前后端联调问题排查顺序',
     '从网络、认证、合同、日志到数据库逐层定位。',
     '联调,Vue,Spring Boot',
     '先确认请求是否发出，再检查状态码和响应合同；认证问题看 JWT 和权限，业务问题看服务日志，数据问题最终用数据库事实对账。',
     'PUBLISHED', 52, 0, 0, 0, FALSE, FALSE,
     DATE_SUB(@demo_now, INTERVAL 2 DAY),
     DATE_SUB(@demo_now, INTERVAL 2 DAY), @demo_now),
    (12008, 1200, 3, '如何验证 AI 功能不是假接口',
     '真实模型、真实数据和失败场景都需要验证。',
     'AI,测试,持久化',
     '至少要确认真实模型返回、数据库配置持久化、超时重试、错误降级和权限隔离。展示时保留一组稳定数据，避免每次都从空库开始。',
     'PUBLISHED', 44, 0, 0, 0, FALSE, TRUE,
     DATE_SUB(@demo_now, INTERVAL 1 DAY),
     DATE_SUB(@demo_now, INTERVAL 1 DAY), @demo_now)
ON DUPLICATE KEY UPDATE
    title = VALUES(title),
    summary = VALUES(summary),
    tags = VALUES(tags),
    content = VALUES(content),
    status = 'PUBLISHED',
    view_count = VALUES(view_count),
    is_hot = VALUES(is_hot),
    is_featured = VALUES(is_featured),
    published_at = VALUES(published_at),
    updated_at = @demo_now;
