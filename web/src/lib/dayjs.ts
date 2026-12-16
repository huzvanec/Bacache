import dayjs from 'dayjs';
import isoWeek from 'dayjs/plugin/isoWeek';
dayjs.extend(isoWeek);
export default dayjs;

export function weekToQuery(d: dayjs.Dayjs): string {
	return `${d.isoWeekYear()}-${String(d.isoWeek()).padStart(2, '0')}`;
}

export function queryToWeek(query: string): dayjs.Dayjs {
	const [year, week] = query.split('-').map(Number);
	// 4. leden je vždy v ISO týdnu 1 daného roku – bezpečný "kotvící" bod
	return dayjs(`${year}-01-04`).isoWeek(week).startOf('isoWeek');
}

/** Number of ISO weeks from the week of `now` to the week of `d` (negative = in the past). */
export function weekOffset(d: dayjs.Dayjs, now: dayjs.Dayjs): number {
	return Math.round(d.startOf('isoWeek').diff(now.startOf('isoWeek'), 'day') / 7);
}

/** Date range of the ISO week of `d`, e.g. `14. 12. – 20. 12. 2026`. */
export function weekRange(d: dayjs.Dayjs): string {
	const start = d.startOf('isoWeek');
	const end = d.endOf('isoWeek');
	const startFormat = start.year() === end.year() ? 'D. M.' : 'D. M. YYYY';
	return `${start.format(startFormat)} – ${end.format('D. M. YYYY')}`;
}
