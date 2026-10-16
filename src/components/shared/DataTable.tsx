'use client';
import { Table, type TableProps } from 'antd';
export function DataTable<T extends object>(props: TableProps<T>) {
  return <Table<T> rowKey="id" size="middle" scroll={{ x: 700 }}
    locale={{ emptyText: 'Chưa có dữ liệu' }} {...props} />;
}
