/** 后端以 ISO 字符串返回 LocalDateTime，统一显示到秒。 */
export function formatDateTime(value?: string | null): string {
  return value ? value.replace('T', ' ').slice(0, 19) : '—';
}

/** 金额固定两位小数，未维护时显示占位符。 */
export function formatMoney(value?: number | null): string {
  return value == null ? '—' : Number(value).toFixed(2);
}
