"use client";
import { useEffect, useRef, useState } from 'react';
import { useInvoice } from '../hooks';
import { Button, Modal, Spin, Tooltip } from 'antd';
import { DownloadOutlined, PrinterOutlined } from '@ant-design/icons';
import { ErrorNotice } from './PurchaseShared';
import styles from './OrderDetail.module.scss';

export function InvoiceActions({ id, available }: { id: number; available: boolean }) {
  const [open, setOpen] = useState(false);
  const [url, setUrl] = useState<string>();
  const [printError, setPrintError] = useState<Error | null>(null);
  const [ready, setReady] = useState(false);
  const frame = useRef<HTMLIFrameElement>(null);
  useEffect(() => () => { if (url) URL.revokeObjectURL(url); }, [url]);
  const pdf = useInvoice(id);
  function load() { pdf.mutate(undefined, { onSuccess: blob => { setReady(false); setUrl(URL.createObjectURL(blob)); } }); }
  function show() { setOpen(true); setPrintError(null); setUrl(undefined); pdf.reset(); load(); }
  function close() { setOpen(false); setUrl(undefined); setReady(false); }
  function download() {
    if (!url) return;
    const link = document.createElement('a'); link.href = url; link.download = `Invoice-ORD-${id}.pdf`; link.click();
  }
  function print() {
    try { if (!frame.current?.contentWindow) throw new Error('Chưa tải được bản in.'); frame.current.contentWindow.focus(); frame.current.contentWindow.print(); }
    catch { setPrintError(new Error('Trình duyệt không mở được hộp thoại in. Bạn có thể tải PDF hoặc mở PDF ở tab mới để in.')); }
  }
  return <>
    <Tooltip title={available ? 'Xem PDF hóa đơn từ hệ thống, in hoặc tải về máy.' : 'Hóa đơn khả dụng sau khi thanh toán được xác nhận.'}>
      <span><Button type="primary" icon={<PrinterOutlined />} size="large" disabled={!available} onClick={show}>In hóa đơn</Button></span>
    </Tooltip>
    <Modal title={`Hóa đơn INV-ORD-${id}`} open={open} onCancel={close} width={960} footer={<div className={styles.invoiceFooter}>
      {url && <a href={url} target="_blank" rel="noopener noreferrer">Mở PDF ở tab mới</a>}
      <Button onClick={close}>Đóng</Button><Button icon={<DownloadOutlined />} disabled={!url || pdf.isPending} onClick={download}>Tải PDF</Button>
      <Button type="primary" icon={<PrinterOutlined />} disabled={!url || !ready || pdf.isPending} onClick={print}>In hóa đơn</Button>
    </div>}>
      <ErrorNotice error={pdf.error} retry={load} /><ErrorNotice error={printError} />
      {url && <p className={styles.previewHint}>Nếu trình duyệt không hiển thị PDF, hãy mở ở tab mới hoặc tải file để xem và in.</p>}{pdf.isPending ? <div className={styles.pdfLoading}><Spin tip="Đang tạo hóa đơn PDF..." /></div> : url && <iframe ref={frame} className={styles.pdfFrame} src={url} title={`PDF hóa đơn đơn hàng ${id}`} onLoad={() => setReady(true)} />}
    </Modal>
  </>;
}



