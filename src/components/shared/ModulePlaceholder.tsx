'use client';
import { Card, Tag, Typography } from 'antd';
import { CheckCircleOutlined, ClockCircleOutlined } from '@ant-design/icons';
import styles from './ModulePlaceholder.module.scss';
export function ModulePlaceholder({ code, title, priority, description, tasks }: {
  code: string; title: string; priority: string; description: string; tasks: string[];
}) {
  return <section>
    <div className={styles.eyebrow}>{code} · {priority}</div>
    <Typography.Title level={2}>{title}</Typography.Title>
    <Typography.Paragraph type="secondary">{description}</Typography.Paragraph>
    <Card className={styles.card}>
      <Tag icon={<CheckCircleOutlined />} color="blue">Đã có khung màn hình</Tag>
      <Typography.Title level={4}>Nội dung sẽ triển khai</Typography.Title>
      <ul className={styles.tasks}>{tasks.map((task) => <li key={task}><ClockCircleOutlined /><span>{task}</span></li>)}</ul>
      <Typography.Paragraph type="secondary">Chức năng của màn này đang được xây dựng. Các thao tác nghiệp vụ chưa được kết nối.</Typography.Paragraph>
    </Card>
  </section>;
}
