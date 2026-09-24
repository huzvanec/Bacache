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
