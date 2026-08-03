INSERT INTO public_school (id, name, type, location, sort_order) VALUES
    (1, '研途大学', '综合类', '上海', 1),
    (2, '未来科技大学', '理工类', '杭州', 2)
ON DUPLICATE KEY UPDATE type=VALUES(type), location=VALUES(location), sort_order=VALUES(sort_order);

INSERT INTO public_major (id, name, category, sort_order) VALUES
    (1, '计算机科学与技术', '工学', 1),
    (2, '人工智能', '工学', 2),
    (3, '工商管理', '管理学', 1)
ON DUPLICATE KEY UPDATE category=VALUES(category), sort_order=VALUES(sort_order);

INSERT INTO school_blessing (id, content) VALUES
    (1, '愿你在新的旅程中找到热爱与方向。'),
    (2, '带着母校的祝福，奔赴更好的未来。')
ON DUPLICATE KEY UPDATE content=VALUES(content);

INSERT INTO success_testimonial (id, avatar, name, title, text, sort_order) VALUES
    (1, '🎓', '研途同学', '计算机专业毕业生', '通过清晰的职位筛选和求职准备，我找到了适合自己的方向。', 1)
ON DUPLICATE KEY UPDATE avatar=VALUES(avatar), name=VALUES(name), title=VALUES(title), text=VALUES(text), sort_order=VALUES(sort_order);
