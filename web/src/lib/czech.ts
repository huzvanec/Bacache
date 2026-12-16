export function dny4pad(howMany: number): string {
	switch (howMany) {
		case 1:
			return '1 den';
		case 2:
		case 3:
		case 4:
			return `${howMany} dny`;
		default:
			return `${howMany} dní`;
	}
}

export function hodiny4pad(howMany: number): string {
	switch (howMany) {
		case 1:
			return '1 hodinu';
		case 2:
		case 3:
		case 4:
			return `${howMany} hodiny`;
		default:
			return `${howMany} hodin`;
	}
}

export function minuty4pad(howMany: number): string {
	switch (howMany) {
		case 1:
			return '1 minutu';
		case 2:
		case 3:
		case 4:
			return `${howMany} minuty`;
		default:
			return `${howMany} minut`;
	}
}

export function paralelniHodiny(howMany: number): string {
	switch (howMany) {
		case 1:
			return '1 paralelní hodina';
		case 2:
		case 3:
		case 4:
			return `${howMany} paralelní hodiny`;
		default:
			return `${howMany} paralelních hodin`;
	}
}

export function zkratkaDne(den: string) {
	switch (den) {
		case 'MONDAY':
			return 'Po';
		case 'TUESDAY':
			return 'Út';
		case 'WEDNESDAY':
			return 'St';
		case 'THURSDAY':
			return 'Čt';
		case 'FRIDAY':
			return 'Pá';
		case 'SATURDAY':
			return 'So';
		case 'SUNDAY':
			return 'Ne';
	}
}

/** Relative name of a week by its offset from the current one, or `null` if it has none. */
export function relativniTyden(offset: number): string | null {
	switch (offset) {
		case -1:
			return 'Minulý týden';
		case 0:
			return 'Tento týden';
		case 1:
			return 'Příští týden';
		default:
			return null;
	}
}
