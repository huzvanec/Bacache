import type { Lesson } from '$types/timetable';

/** A card of the deck: the parallel rows it shows. */
export type DeckCard = Lesson[][];

/**
 * Whether the whole class has the lesson: exactly one group, the class itself.
 * `classAbbreviation` is `null` outside class timetables; then nothing is whole-class.
 */
export function isWholeClassLesson(lesson: Lesson, classAbbreviation: string | null): boolean {
	return (
		classAbbreviation !== null &&
		lesson.groups.length === 1 &&
		lesson.groups[0]!.abbreviation === classAbbreviation
	);
}

/** An anchor row of the base card: every lesson in it is whole-class. */
export function isAnchorRow(row: Lesson[], classAbbreviation: string | null): boolean {
	return row.length > 0 && row.every((lesson) => isWholeClassLesson(lesson, classAbbreviation));
}

function lessonsOverlap(a: Lesson, b: Lesson): boolean {
	return a.start.seconds < b.end.seconds && b.start.seconds < a.end.seconds;
}

function rowsOverlap(a: Lesson[], b: Lesson[]): boolean {
	return a.some((x) => b.some((y) => lessonsOverlap(x, y)));
}

/**
 * Splits one time window of parallel rows into the cards of a deck.
 *
 * Without whole-class lessons every row is its own card. Otherwise the first card is the base card:
 * all anchor rows (only whole-class lessons) plus the rows that only fill their gaps (split groups),
 * as long as they overlap no anchor row and keep every sub-window of the base card at `maxRows`
 * rows at most. Every other row is a card of its own, in the given order.
 */
export function buildDeckCards(
	rows: Lesson[][],
	opts: { classAbbreviation: string | null; maxRows: number }
): DeckCard[] {
	const anchors = rows.filter((row) => isAnchorRow(row, opts.classAbbreviation));
	if (anchors.length === 0) return rows.map((row) => [row]);

	const base: DeckCard = [...anchors];
	const rest: DeckCard[] = [];
	for (const row of rows) {
		if (anchors.includes(row)) continue;
		const joins =
			!anchors.some((anchor) => rowsOverlap(anchor, row)) &&
			subWindows([...base, row]).every((subWindow) => subWindow.length <= opts.maxRows);
		if (joins) base.push(row);
		else rest.push([row]);
	}
	return [base, ...rest];
}

/** Splits a card into independent sub-windows: groups of rows connected by time overlap, in row order. */
export function subWindows(card: DeckCard): Lesson[][][] {
	// Union-find over the rows of the card.
	const parent = card.map((_, index) => index);
	const find = (index: number): number => {
		while (parent[index] !== index) index = parent[index] = parent[parent[index]!]!;
		return index;
	};
	for (let i = 0; i < card.length; i++) {
		for (let j = i + 1; j < card.length; j++) {
			if (rowsOverlap(card[i]!, card[j]!)) parent[find(j)] = find(i);
		}
	}

	const components = new Map<number, Lesson[][]>();
	card.forEach((row, index) => {
		const root = find(index);
		const component = components.get(root);
		if (component) component.push(row);
		else components.set(root, [row]);
	});

	const earliestStart = (component: Lesson[][]) =>
		Math.min(...component.flat().map((lesson) => lesson.start.seconds));
	return [...components.values()].sort((a, b) => earliestStart(a) - earliestStart(b));
}

/**
 * Whether the lesson at `index` of a row runs straight on from the previous one (no break), so
 * their tiles are drawn joined. A deck's window can span breaks, e.g. next to a whole-day lesson.
 */
export function touchesPrevious(row: Lesson[], index: number): boolean {
	const previous = row[index - 1];
	return !!previous && previous.end.seconds >= row[index]!.start.seconds;
}

/** Whether the lesson at `index` of a row continues straight into the next one (no break). */
export function touchesNext(row: Lesson[], index: number): boolean {
	const next = row[index + 1];
	return !!next && row[index]!.end.seconds >= next.start.seconds;
}
