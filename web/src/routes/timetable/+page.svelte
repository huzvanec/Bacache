<script lang="ts" module>
	import { toast } from 'svelte-sonner';

	const timetableTypes = ['class', 'teacher', 'room'] as const;
	const MIN_DATA_AGE_MINUTES: Record<TimetableType, number> = {
		class: 15,
		teacher: 3 * 60,
		room: 3 * 60
	} as const;
	const WARNING_DATA_AGE_MINUTES: Record<TimetableType, number> = {
		class: 60,
		teacher: 12 * 60,
		room: 12 * 60
	} as const;

	// Time scale of the grid: the available width is spread over the day, within these bounds.
	const PX_PER_MINUTE_MIN = 2;
	const PX_PER_MINUTE_MAX = 3.5;
	// Day label column (fixed width, fits `30.12.`) and the gap after it.
	const DAY_COLUMN_PX = 48;
	const DAY_GAP_PX = 8;
	// Keeps a fitted grid off the right edge; the measured width is rounded to whole pixels.
	const GRID_END_PADDING_PX = 4;
	// Time label box (`HH:MM` in text-xs) and the minimum distance of two labels in one tier.
	const LABEL_WIDTH_PX = 32;
	const LABEL_MIN_GAP_PX = 40;
	// Approximate half width of the now pill (`HH:mm` with padding).
	const NOW_PILL_HALF_PX = 22;
	// Minimum height of one parallel lesson row; a window with more rows than fit becomes a stack.
	const MIN_PARALLEL_ROW_PX = 28;
	const MIN_PARALLEL_ROW_PX_LG = 36;

	export type TimetableType = (typeof timetableTypes)[number];

	interface TimetableFetchOptions {
		update?: boolean;
		timetableType: TimetableType;
		uuid: string;
		date: dayjs.Dayjs;
	}

	async function fetchTimetable(opts: TimetableFetchOptions): Promise<Timetable | undefined> {
		const dateStr = opts.date.format('YYYY-MM-DD');

		async function getTimetable(): Promise<Timetable> {
			let endPt: string;

			switch (opts.timetableType) {
				case 'class':
					endPt = 'classes';
					break;
				case 'teacher':
					endPt = 'teachers';
					break;
				case 'room':
					endPt = 'rooms';
					break;
			}

			return await api
				.get(`/${endPt}/${opts.uuid}/timetable/actual/${dateStr}?update=${opts.update ?? false}`)
				.json<Timetable>();
		}

		function bakalariOfflineToast() {
			toast.error('Nepodařilo se spojit s Bakaláři serverem', {
				style: 'color: red;',
				duration: 10_000
			});
		}

		let timetable: Timetable;
		try {
			timetable = await getTimetable();
		} catch (error) {
			if (error instanceof HTTPError && error.response.status === 502) {
				bakalariOfflineToast();
				return undefined;
			}
			throw error;
		}

		if (timetable.bakalari_online === false) {
			bakalariOfflineToast();
		}

		return timetable;
	}

	function buildDataAgeMessage(ageMinutes: number) {
		if (ageMinutes === 0) return 'Data jsou aktuální';

		let minutes = ageMinutes;
		let hours = Math.floor(minutes / 60);
		minutes %= 60;
		let days = Math.floor(hours / 24);
		hours %= 24;

		return `Data jsou stará ${days ? dny4pad(days) + ' ' : ''} ${hours ? hodiny4pad(hours) + ' a ' : ''} ${minuty4pad(minutes)}`;
	}
</script>

<script lang="ts">
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import {
		api,
		fetchSchoolClasses,
		fetchSchools,
		fetchSchoolRooms,
		fetchSchoolTeachers,
		isAuthenticated
	} from '$lib/api.svelte';
	import Header from '$lib/components/header/header.svelte';
	import Logo from '$lib/components/logo/logo.svelte';
	import EntityCommand from '$lib/components/timetable-controls/entity-command.svelte';
	import SchoolSelect from '$lib/components/timetable-controls/school-select.svelte';
	import TimetablePicker from '$lib/components/timetable-controls/timetable-picker.svelte';
	import TypeToggle, {
		TIMETABLE_TYPE_LABELS
	} from '$lib/components/timetable-controls/type-toggle.svelte';
	import Button from '$lib/components/ui/button/button.svelte';
	import * as Drawer from '$lib/components/ui/drawer';
	import * as Empty from '$lib/components/ui/empty';
	import * as Popover from '$lib/components/ui/popover';
	import Skeleton from '$lib/components/ui/skeleton/skeleton.svelte';
	import UserMenu from '$lib/components/user-menu/user-menu.svelte';
	import { cn } from '$lib/utils';
	import {
		CalendarXIcon,
		ChevronLeftIcon,
		ChevronRightIcon,
		ChevronDownIcon,
		ChevronsUpDownIcon,
		RotateCwFadingClockIcon,
		SchoolIcon,
		TriangleAlertIcon
	} from '@lucide/svelte';
	import { onMount, tick, untrack } from 'svelte';
	import { MediaQuery } from 'svelte/reactivity';

	import { page } from '$app/state';
	import type { ResolvedPathname } from '$app/types';
	import DayEvent from '$lib/components/day-event/day-event.svelte';
	import Lesson from '$lib/components/lesson/lesson.svelte';
	import LessonStack, { DECK_PILL_ROOM_PX } from '$lib/components/lesson-stack/lesson-stack.svelte';
	import Loading from '$lib/components/loading/loading.svelte';
	import RequireConnection from '$lib/components/require-connection/require-connection.svelte';
	import * as ButtonGroup from '$lib/components/ui/button-group';
	import * as Tooltip from '$lib/components/ui/tooltip';
	import ScrollArea from '$lib/components/ui/scroll-area/scroll-area.svelte';
	import { clock } from '$lib/clock.svelte';
	import { dny4pad, hodiny4pad, minuty4pad, relativniTyden, zkratkaDne } from '$lib/czech';
	import { buildDeckCards } from '$lib/deck';
	import dayjs, { queryToWeek, weekOffset, weekRange, weekToQuery } from '$lib/dayjs';
	import { asSafeReturnUrl } from '$lib/return';
	import type { School } from '$types/school';
	import type { ClassTimetable, DayTime, Lesson as LessonData, Timetable } from '$types/timetable';
	import { HTTPError } from 'ky';
	import { RETURN_QUERY_KEY } from '../login/+page.svelte';
	import { type NamedEntity } from '$types/generic';

	const SCHOOL_COUNT_KEY = 'school-count';

	let timetableType = $state<TimetableType>('class');

	let schools = $state<School[] | null>(null);
	let schoolsFailed = $state<boolean>(false);
	let schoolUuid = $state<string | null>(null);

	// Whether to reserve space for the school picker while schools are loading (avoids layout shift).
	const storedSchoolCount = Number(localStorage.getItem(SCHOOL_COUNT_KEY) ?? 0);

	const noSchools = $derived(schools !== null && schools.length === 0);
	const schoolName = $derived(schools?.find((s) => s.uuid === schoolUuid)?.name ?? '...');
	const multipleSchools = $derived(!!schools && schools.length >= 2);
	// mobile only: whether the top menu shows the picker and the data age
	const showControls = $derived(!noSchools && !schoolsFailed);

	let comboOpen = $state<boolean>(false);
	let comboOptions = $state<NamedEntity[] | null>(null);
	let comboValue = $state<string | null>(null);
	let comboTriggerRef = $state<HTMLButtonElement>(null!);
	// mobile only: the picker drawer
	let drawerOpen = $state<boolean>(false);
	let pickerButtonRef = $state<HTMLButtonElement | null>(null);
	let topMenuHeight = $state(0);
	// The top menu stays above the drawer while the drawer is visible, including its closing animation.
	// Not always: menus and tooltips opened from it (z-50) would be hidden under it.
	// Tracked by the drawer's content itself: it is mounted until its closing animation ends, however it was
	// closed (vaul's `onAnimationEnd` only fires when vaul closes the drawer itself, and on a fixed timer).
	let drawerVisible = $state<boolean>(false);
	function trackDrawerVisible() {
		drawerVisible = true;
		return () => {
			drawerVisible = false;
		};
	}

	// Class / teacher UUID from the URL; used once, when the first options load.
	let urlComboValue: string | null = null;

	onMount(async () => {
		const rememberedType = localStorage.getItem('last-type');
		timetableType = timetableTypes.find((t) => t === rememberedType) ?? timetableType;

		// the URL takes precedence over the remembered type
		for (const type of timetableTypes) {
			if (page.url.searchParams.has(type)) {
				timetableType = type;
				urlComboValue = page.url.searchParams.get(type);
				break;
			}
		}

		const weekQuery = page.url.searchParams.get('w');
		if (weekQuery) selectedDate = queryToWeek(weekQuery);

		if (!(await isAuthenticated())) {
			const login = new URL(resolve('/login'), window.location.origin);
			login.searchParams.set(RETURN_QUERY_KEY, asSafeReturnUrl(window.location.href));

			// eslint-disable-next-line svelte/no-navigation-without-resolve
			goto(login);
			return;
		}

		let loaded: School[];
		try {
			loaded = await fetchSchools();
		} catch (error) {
			console.error('Failed to fetch schools', error);
			toast.error('Nepodařilo se načíst školy');
			schoolsFailed = true;
			return;
		}

		localStorage.setItem(SCHOOL_COUNT_KEY, String(loaded.length));
		schools = loaded;
		if (loaded.length === 0) return;

		const candidates = [page.url.searchParams.get('school'), localStorage.getItem('last-school')];
		schoolUuid = candidates.find((c) => c && loaded.some((s) => s.uuid === c)) ?? loaded[0].uuid;
	});

	// Writes the selection to the URL and remembers it. Only reads state, never changes it.
	$effect(() => {
		const school = schoolUuid;
		const type = timetableType;
		const value = comboValue;
		const selectedDayJs = selectedDate;

		if (!school) return;

		console.debug(`Updating query params for school '${school}', type '${type}', value '${value}'`);

		untrack(() => {
			// eslint-disable-next-line svelte/prefer-svelte-reactivity
			const params = new URLSearchParams(page.url.searchParams);
			timetableTypes.forEach((t) => params.delete(t));
			params.set('school', school);
			localStorage.setItem('last-school', school);
			localStorage.setItem('last-type', type);
			if (value) {
				params.set(type, value);
				localStorage.setItem(`last-${school}-${type}`, value);
			}
			params.set('w', weekToQuery(selectedDayJs));

			const path = resolve(
				...([page.route.id, page.params] as unknown as Parameters<typeof resolve>)
			);

			goto(`${path}?${params}` as ResolvedPathname, {
				replaceState: true,
				keepFocus: true
			});
		});
	});

	// Loads the options for the selected school and type, then picks the value.
	let optionsRequest = 0;
	$effect(() => {
		const school = schoolUuid;
		const type = timetableType;
		if (!school) return;

		untrack(() => {
			const request = ++optionsRequest;
			(async () => {
				console.debug(`Fetching combo options for school '${school}', type '${type}'`);

				let options: NamedEntity[];
				try {
					switch (type) {
						case 'class':
							options = await fetchSchoolClasses(school);
							break;
						case 'teacher':
							options = await fetchSchoolTeachers(school);
							break;
						case 'room':
							options = await fetchSchoolRooms(school);
							break;
					}
				} catch (error) {
					if (request !== optionsRequest) return;
					console.error('Failed to fetch combo options', error);
					toast.error('Nepodařilo se načíst seznam');
					comboOptions = [];
					timetable = undefined;
					return;
				}
				if (request !== optionsRequest) return; // superseded by a newer school / type

				const has = (uuid: string | null) => !!uuid && options.some((o) => o.uuid === uuid);
				const fromUrl = urlComboValue;
				urlComboValue = null;
				const remembered = localStorage.getItem(`last-${school}-${type}`);

				comboOptions = options;
				comboValue = has(fromUrl)
					? fromUrl
					: has(remembered)
						? remembered
						: (options[0]?.uuid ?? null);
				if (!comboValue) timetable = undefined;
			})();
		});
	});

	let timetableRequest = 0;
	$effect(() => {
		const value = comboValue;
		const type = timetableType;
		const date = selectedDate;
		const request = ++timetableRequest; // also invalidates in-flight requests when value is cleared
		if (!value) return;

		(async () => {
			timetable = null;
			try {
				const result = await fetchTimetable({
					date,
					uuid: value,
					timetableType: type,
					update: false
				});
				if (request === timetableRequest) timetable = result;
			} catch (error) {
				if (request !== timetableRequest) return;
				console.error('Failed to fetch timetable', error);
				const first = comboOptions?.[0]?.uuid ?? null;
				if (first && first !== value) {
					comboValue = first; // try resetting to the first option
				} else {
					timetable = undefined;
				}
			}
		})();
	});

	function changeSchool(newSchool: string) {
		if (!newSchool || newSchool === schoolUuid) return;
		comboOptions = null;
		comboValue = null;
		timetable = null;
		schoolUuid = newSchool;
	}

	function closeAndFocusTrigger() {
		comboOpen = false;
		tick().then(() => {
			comboTriggerRef.focus();
		});
	}

	function selectFromDrawer(uuid: string) {
		comboValue = uuid;
		drawerOpen = false;
	}

	let selectedDate = $state(dayjs());

	function nextWeek() {
		selectedDate = selectedDate.add(1, 'week');
	}

	function previousWeek() {
		selectedDate = selectedDate.subtract(1, 'week');
	}

	let timetable = $state<Timetable | null | undefined>(null);

	const dataAgeMinutes = $derived<number | null>(
		// max: the shared clock may lag behind a freshly fetched timestamp by up to one tick
		timetable ? Math.max(0, clock.now.diff(dayjs(timetable.data_timestamp), 'minute')) : null
	);

	const weekLabel = $derived(relativniTyden(weekOffset(selectedDate, clock.now)));

	const refreshDisabled = $derived(
		dataAgeMinutes === null || dataAgeMinutes <= MIN_DATA_AGE_MINUTES[timetableType]
	);

	async function refresh() {
		timetable = null;
		timetable = await fetchTimetable({
			date: selectedDate,
			timetableType: timetableType,
			uuid: comboValue!,
			update: true
		});
	}

	// Width of the timetable area (the scroll viewport has the same width).
	let containerWidth = $state(0);
	let viewportRef = $state<HTMLElement | null>(null);

	// Height of the lessons area of each day (all days have the same height); same breakpoint as Tailwind `lg`.
	const lessonsAreaHeights = $state<number[]>([]);
	const isLg = new MediaQuery('min-width: 64rem');

	// The drawer only exists below lg: don't let it reopen after the viewport crosses lg and back.
	$effect(() => {
		if (isLg.current) drawerOpen = false;
	});

	function maxParallelRows(lessonsAreaHeight: number | undefined): number {
		// Not measured yet: don't collapse, so windows that fit never flash as a stack.
		if (lessonsAreaHeight === undefined) return Infinity;
		const minRowPx = isLg.current ? MIN_PARALLEL_ROW_PX_LG : MIN_PARALLEL_ROW_PX;
		return Math.max(1, Math.floor(lessonsAreaHeight / minRowPx));
	}

	// In a class timetable the deck keeps the class's whole-class lessons together (see `buildDeckCards`).
	const classAbbreviation = $derived(
		timetableType === 'class' && timetable && 'class' in timetable
			? (timetable as ClassTimetable).class.abbreviation
			: null
	);

	/** Whether a time window of a day is drawn as a deck: too many rows, and more than one card. */
	function isDeck(parallelGroups: LessonData[][], dayIndex: number): boolean {
		const maxRows = maxParallelRows(lessonsAreaHeights[dayIndex]);
		if (parallelGroups.length <= maxRows) return false;
		return buildDeckCards(parallelGroups, { classAbbreviation, maxRows }).length > 1;
	}

	// When a day ends with a deck, its pager pill sits right of the grid: keep room for it there,
	// so the lessons shrink a little instead of the pill causing horizontal overflow.
	const gridEndReserve = $derived(
		timetable?.days.some((day, dayIndex) => {
			const lastWindow = day.lessons.at(-1);
			return !!lastWindow && isDeck(lastWindow, dayIndex);
		})
			? DECK_PILL_ROOM_PX
			: 0
	);
	const availableWidth = $derived(
		Math.max(0, containerWidth - DAY_COLUMN_PX - DAY_GAP_PX - GRID_END_PADDING_PX - gridEndReserve)
	);

	const startSeconds = $derived(timetable?.earliest_start?.seconds ?? 0);
	const spanMinutes = $derived(
		timetable ? Math.max(0, ((timetable.latest_end?.seconds ?? 0) - startSeconds) / 60) : 0
	);
	const pxPerMinute = $derived(
		spanMinutes === 0
			? PX_PER_MINUTE_MIN
			: Math.min(Math.max(availableWidth / spanMinutes, PX_PER_MINUTE_MIN), PX_PER_MINUTE_MAX)
	);
	// A week without lessons (e.g. holidays) has no span: let its day events fill the available width.
	const gridWidth = $derived(spanMinutes === 0 ? availableWidth : spanMinutes * pxPerMinute);
	// A short span leaves free space right of the grid: day events use it, so their title stays readable.
	const dayEventWidth = $derived(Math.max(gridWidth, availableWidth));

	function secondsToX(seconds: number): number {
		return ((seconds - startSeconds) / 60) * pxPerMinute;
	}

	interface TimeLine {
		time: DayTime;
		x: number;
		// left edge of the label, kept inside the grid
		labelLeft: number;
		// 0 = top row of the header, 1 = second row, null = label hidden
		tier: 0 | 1 | null;
	}

	const timeLines = $derived.by<TimeLine[] | null>(() => {
		if (!timetable) return null;
		const times = new Map<number, { time: DayTime; count: number }>();
		timetable.days
			.flatMap((day) => day.lessons)
			.flatMap((lessonGroup) => lessonGroup)
			.flatMap((studentGroups) => studentGroups)
			.flatMap((lessons) => lessons)
			.forEach((lesson) => {
				times.getOrInsert(lesson.start.seconds, { time: lesson.start, count: 0 }).count++;
				times.getOrInsert(lesson.end.seconds, { time: lesson.end, count: 0 }).count++;
			});

		const lines: TimeLine[] = times
			.values()
			.toArray()
			.sort((a, b) => a.time.seconds - b.time.seconds)
			.map(({ time }) => {
				const x = secondsToX(time.seconds);
				const labelLeft = Math.max(0, Math.min(x - LABEL_WIDTH_PX / 2, gridWidth - LABEL_WIDTH_PX));
				return { time, x, labelLeft, tier: null };
			});

		// Greedy placement: the most used times first, then earlier times first.
		const byPriority = lines.toSorted(
			(a, b) =>
				times.get(b.time.seconds)!.count - times.get(a.time.seconds)!.count ||
				a.time.seconds - b.time.seconds
		);
		const placed: [number[], number[]] = [[], []];
		for (const line of byPriority) {
			for (const tier of [0, 1] as const) {
				if (placed[tier].every((left) => Math.abs(left - line.labelLeft) >= LABEL_MIN_GAP_PX)) {
					placed[tier].push(line.labelLeft);
					line.tier = tier;
					break;
				}
			}
		}
		return lines;
	});

	// Position of the now line, or null when none of the displayed days is today or it's outside school hours.
	const nowX = $derived.by<number | null>(() => {
		if (!timetable?.earliest_start || !timetable.latest_end) return null;
		const now = clock.now;
		if (!timetable.days.some((day) => dayjs(day.date).isSame(now, 'day'))) return null;
		const seconds = now.diff(now.startOf('day'), 'second');
		if (seconds < timetable.earliest_start.seconds || seconds > timetable.latest_end.seconds)
			return null;
		return secondsToX(seconds);
	});

	// Once per loaded timetable: scroll so the now line is about a third from the left when it's off-screen.
	let autoScrolledFor: Timetable | null = null;
	$effect(() => {
		const loaded = timetable;
		const viewport = viewportRef;
		const x = nowX;
		if (!loaded || !viewport || containerWidth === 0 || autoScrolledFor === loaded) return;
		autoScrolledFor = loaded;
		if (x === null) return;

		const lessonsWidth = viewport.clientWidth - DAY_COLUMN_PX - DAY_GAP_PX;
		if (x >= viewport.scrollLeft && x <= viewport.scrollLeft + lessonsWidth) return;
		viewport.scrollTo({ left: Math.max(0, x - lessonsWidth / 3) });
	});

	function setTimetableType(newType: TimetableType) {
		if (newType === timetableType) return;
		timetable = null;
		comboOptions = null;
		comboValue = null;
		timetableType = newType;
	}

	const comboSelectedEntity = $derived(comboOptions?.find((f) => f.uuid === comboValue));
	// full name of a teacher, abbreviation of a class or room
	const comboSelectedFull = $derived(
		timetableType === 'teacher'
			? (comboSelectedEntity?.name ?? comboSelectedEntity?.abbreviation)
			: comboSelectedEntity?.abbreviation
	);
</script>

{#snippet weekNav(className: string)}
	<!-- constant width, so the arrows don't move when the label changes -->
	<ButtonGroup.Root class={cn('flex', className)}>
		<Button variant="outline" onclick={previousWeek} aria-label="Předchozí týden">
			<ChevronLeftIcon />
		</Button>
		<Tooltip.Provider>
			<Tooltip.Root>
				<Tooltip.Trigger onclick={() => (selectedDate = dayjs())}>
					{#snippet child({ props })}
						<Button {...props} class="min-w-0 flex-1 whitespace-nowrap" variant="outline">
							{#if weekLabel}
								<span>{weekLabel}</span>
							{:else}
								<span>Týden</span>
								<span>{selectedDate.isoWeek()}/{selectedDate.isoWeekYear()}</span>
							{/if}
						</Button>
					{/snippet}
				</Tooltip.Trigger>
				<Tooltip.Content>{weekRange(selectedDate)}</Tooltip.Content>
			</Tooltip.Root>
		</Tooltip.Provider>
		<Button variant="outline" onclick={nextWeek} aria-label="Příští týden">
			<ChevronRightIcon />
		</Button>
	</ButtonGroup.Root>
{/snippet}

{#snippet dataAge(className: string)}
	{#if timetable}
		<span
			class={cn(
				'shrink-0 whitespace-nowrap',
				dataAgeMinutes! >= WARNING_DATA_AGE_MINUTES[timetableType] && 'text-red-500',
				className
			)}
		>
			{buildDataAgeMessage(dataAgeMinutes!)}
		</span>
	{/if}
{/snippet}

<RequireConnection>
	<div
		class="absolute top-0 left-0 flex h-dvh w-full flex-col overflow-clip max-lg:pb-[env(safe-area-inset-bottom)]"
	>
		{#if isLg.current}
			<Header />
		{:else}
			<!-- While the drawer is visible: above its overlay and clickable; the drawer slides out from under it. -->
			<div
				class={cn(
					'relative grid grid-cols-[auto_minmax(0,1fr)_auto] items-center gap-x-3 gap-y-2 bg-background px-3 pt-[calc(0.5rem+env(safe-area-inset-top))] pb-2',
					drawerVisible && 'pointer-events-auto z-60'
				)}
				bind:clientHeight={topMenuHeight}
			>
				<a href={resolve('/')} class="self-center" aria-label="Bacache">
					<Logo sizeRem={2} singleLetterUpToLg={true} />
				</a>
				{@render weekNav('w-full min-w-0')}
				<UserMenu />
				{#if showControls}
					{#if comboOptions || drawerOpen}
						<Button
							bind:ref={pickerButtonRef}
							variant="outline"
							class="col-span-2 w-full min-w-0 justify-start"
							aria-haspopup="dialog"
							aria-expanded={drawerOpen}
							onclick={() => (drawerOpen = !drawerOpen)}
						>
							<span class="shrink-0 text-muted-foreground">
								{TIMETABLE_TYPE_LABELS[timetableType]}
							</span>
							<span class="min-w-0 flex-1 truncate text-left font-medium">
								{comboSelectedFull || '...'}
							</span>
							<ChevronDownIcon
								class={cn('opacity-50 transition-transform', drawerOpen && 'rotate-180')}
							/>
						</Button>
					{:else}
						<Skeleton class="col-span-2 h-8 w-full" />
					{/if}
					{#if comboValue}
						<Button
							variant="outline"
							size="icon-lg"
							aria-label="Aktualizovat"
							title="Aktualizovat"
							disabled={refreshDisabled}
							onclick={refresh}
						>
							<RotateCwFadingClockIcon />
						</Button>
					{:else}
						<Skeleton class="size-9" />
					{/if}
					<p class="col-span-3 flex h-4 min-w-0 items-center gap-1.5 text-xs text-muted-foreground">
						{#if multipleSchools}
							<span class="min-w-0 truncate">{schoolName}</span>
							{#if timetable}<span class="shrink-0">·</span>{/if}
						{/if}
						{@render dataAge('')}
					</p>
				{/if}
			</div>
			<Drawer.Root bind:open={drawerOpen} direction="top">
				<!-- Starts below the top menu and covers only part of the timetable. Fixed height, so switching
				     the type doesn't resize it while the list loads. -->
				<Drawer.Content
					class="data-[vaul-drawer-direction=top]:max-h-none"
					style="top: {topMenuHeight}px; height: calc(85dvh - {topMenuHeight}px);"
					onOpenAutoFocus={(e) => e.preventDefault()}
					onInteractOutside={(e) => {
						// the picker button toggles the drawer itself
						if (pickerButtonRef?.contains(e.target as Node)) e.preventDefault();
					}}
				>
					<Drawer.Title class="sr-only">Výběr rozvrhu</Drawer.Title>
					<!-- vaul treats scrolling inside a top drawer as dragging it: only the handle drags -->
					<div class="flex min-h-0 flex-1 flex-col" data-vaul-no-drag>
						<TimetablePicker
							class="flex-1 p-4"
							{schools}
							{schoolUuid}
							onSchoolChange={changeSchool}
							{timetableType}
							onTypeChange={setTimetableType}
							options={comboOptions}
							value={comboValue}
							onSelect={selectFromDrawer}
						/>
					</div>
					<!-- drag handle; the generated one is only drawn for bottom drawers -->
					<div class="shrink-0 pt-1 pb-3" {@attach trackDrawerVisible}>
						<div class="mx-auto h-1 w-[100px] rounded-full bg-muted"></div>
					</div>
				</Drawer.Content>
			</Drawer.Root>
		{/if}
		<main class="flex min-h-0 flex-1 flex-col">
			{#if noSchools}
				<Empty.Root>
					<Empty.Header class="max-w-md lg:max-w-4xl">
						<Empty.Media variant="icon" class="size-12 rounded-xl lg:size-14">
							<SchoolIcon class="size-6 lg:size-7" />
						</Empty.Media>
						<Empty.Title class="font-sans text-lg break-words lg:text-4xl">
							Nemáte přístup k žádné škole
							<span class="whitespace-nowrap">˘︿˘</span>
						</Empty.Title>
						<Empty.Description class="text-base break-words lg:text-xl">
							Přístup ke škole přidává správce.
						</Empty.Description>
					</Empty.Header>
				</Empty.Root>
			{:else if schoolsFailed}
				<Empty.Root>
					<Empty.Header class="max-w-md lg:max-w-4xl">
						<Empty.Media variant="icon" class="size-12 rounded-xl text-destructive lg:size-14">
							<TriangleAlertIcon class="size-6 lg:size-7" />
						</Empty.Media>
						<Empty.Title class="font-sans text-lg break-words text-destructive lg:text-4xl">
							Školy se nepodařilo načíst
							<span class="whitespace-nowrap">˘︿˘</span>
						</Empty.Title>
					</Empty.Header>
					<Empty.Content>
						<Button variant="outline" size="lg" onclick={() => location.reload()}>
							Zkusit znovu
						</Button>
					</Empty.Content>
				</Empty.Root>
			{:else}
				{#if isLg.current}
					<div class="flex min-h-0 w-full flex-row justify-between gap-2 p-2">
						<div class="flex min-w-0 flex-row gap-2">
							{#if schools && multipleSchools}
								<SchoolSelect
									{schools}
									value={schoolUuid}
									onValueChange={changeSchool}
									class="w-56"
								/>
							{:else if schools === null && !schoolsFailed && storedSchoolCount >= 2}
								<Skeleton class="h-8 w-56" />
							{/if}
							<div class="flex justify-between gap-2">
								<TypeToggle value={timetableType} onValueChange={setTimetableType} />

								<div class={cn('w-35', timetableType !== 'class' && 'w-56')}>
									{#if comboOptions}
										<Popover.Root bind:open={comboOpen}>
											<Popover.Trigger bind:ref={comboTriggerRef}>
												{#snippet child({ props })}
													<Button
														{...props}
														variant="outline"
														class="w-full justify-between"
														role="combobox"
													>
														<span class="truncate">
															{comboSelectedFull || '...'}
															{#if timetableType === 'room' && comboSelectedEntity?.name && comboSelectedEntity.name !== comboSelectedEntity.abbreviation}
																<span class="text-muted-foreground">
																	{comboSelectedEntity.name}
																</span>
															{/if}
														</span>
														<ChevronsUpDownIcon class="opacity-50" />
													</Button>
												{/snippet}
											</Popover.Trigger>
											<Popover.Content class="w-70 p-0">
												<EntityCommand
													{timetableType}
													options={comboOptions}
													value={comboValue}
													onSelect={(uuid) => {
														comboValue = uuid;
														closeAndFocusTrigger();
													}}
												/>
											</Popover.Content>
										</Popover.Root>
									{:else}
										<Skeleton class="h-8 w-full" />
									{/if}
								</div>
							</div>
						</div>
						<div class="flex justify-between gap-2">
							{@render weekNav('w-56')}
							{#if comboValue}
								<Button variant="outline" class="w-35" disabled={refreshDisabled} onclick={refresh}>
									<RotateCwFadingClockIcon />
									Aktualizovat
								</Button>
							{:else}
								<Skeleton class="h-8 w-35" />
							{/if}
						</div>
					</div>
				{/if}
				<div
					class="relative flex min-h-0 w-full flex-1 flex-col bg-secondary/90"
					bind:clientWidth={containerWidth}
				>
					{#if timetable === null}
						<div class="flex size-full flex-col items-center justify-center gap-4">
							<Loading sizePx={160} />
							{#if timetableType === 'teacher'}
								<p>Učitelský rozvrh může trvat déle...</p>
							{:else if timetableType === 'room'}
								<p>Rozvrh místnosti může trvat déle...</p>
							{/if}
						</div>
					{:else if timetable === undefined}
						<Empty.Root>
							<Empty.Header class="max-w-md lg:max-w-4xl">
								<Empty.Media variant="icon" class="size-12 rounded-xl lg:size-14">
									<CalendarXIcon class="size-6 lg:size-7" />
								</Empty.Media>
								<Empty.Title class="font-sans text-lg break-words lg:text-4xl">
									Tenhle rozvrh bohužel nemáme
									<span class="whitespace-nowrap">˘︿˘</span>
								</Empty.Title>
								<Empty.Description class="text-base break-words lg:text-xl">
									Zkuste to znovu později.
								</Empty.Description>
							</Empty.Header>
						</Empty.Root>
					{:else}
						{#if isLg.current}
							<p class="m-1 text-base">{@render dataAge('')}</p>
						{/if}
						<ScrollArea orientation="both" class="h-full min-h-0 min-w-0 flex-1" bind:viewportRef>
							<div
								style:--day-w="{DAY_COLUMN_PX}px"
								style:--day-g="{DAY_GAP_PX}px"
								style:--grid-w="{gridWidth}px"
								class="relative flex h-full flex-col"
							>
								<!-- Hlavičkový řádek -->
								<div class="flex h-10 shrink-0 gap-[calc(var(--day-g))]">
									<div
										class="sticky left-0 z-40 w-[calc(var(--day-w))] shrink-0 rounded-tr-lg border-b-2 border-card bg-card/50 backdrop-blur-sm"
									></div>
								</div>

								<div class="flex h-full flex-col">
									{#each timetable.days as day, dayIndex (day.date)}
										{@const date = dayjs(day.date)}
										<div class="relative flex h-1/6 flex-1 items-center gap-[calc(var(--day-g))]">
											<div
												class={cn(
													'sticky left-0 z-40 flex h-full w-[calc(var(--day-w))] shrink-0 flex-col items-center justify-center border-b-2 border-card bg-card/50 backdrop-blur-sm',
													date.isSame(clock.now, 'day') && 'bg-amber-900/50'
												)}
											>
												<h1 class="font-bold">{zkratkaDne(day.day_of_week)}</h1>
												<p>{date.date()}.{date.month() + 1}.</p>
											</div>
											<!-- While a deck card is dragged or thrown, lift the day over the neighbouring days. -->
											<div
												class="relative z-30 flex h-5/6 max-h-35 min-h-20 w-[calc(var(--grid-w))] shrink-0 has-data-moving:z-35"
												bind:clientHeight={lessonsAreaHeights[dayIndex]}
												style:width={day.lessons.length === 0 && day.day_description
													? `${dayEventWidth}px`
													: undefined}
												style:margin-right="{gridEndReserve}px"
											>
												{#if day.lessons.length != 0}
													{#each day.lessons as parallelGroups (parallelGroups[0][0].start.seconds)}
														{#if isDeck(parallelGroups, dayIndex)}
															<LessonStack
																{timetable}
																{day}
																{timetableType}
																{parallelGroups}
																{classAbbreviation}
																maxRows={maxParallelRows(lessonsAreaHeights[dayIndex])}
															/>
														{:else}
															{#each parallelGroups as lessonGroup, parallelGroupIndex (parallelGroupIndex)}
																{#each lessonGroup as lesson, index (`${lesson.start.time}-${index}`)}
																	<Lesson
																		{timetable}
																		{lesson}
																		{day}
																		{timetableType}
																		parallelGroups={parallelGroups.length}
																		{parallelGroupIndex}
																		adjacentLeft={index > 0}
																		adjacentRight={index < lessonGroup.length - 1}
																	/>
																{/each}
															{/each}
														{/if}
													{/each}
												{:else if day.day_description}
													<DayEvent {day} />
												{/if}
											</div>
										</div>
									{/each}
								</div>
								<div
									class="pointer-events-none absolute top-0 left-[calc(var(--day-w)+var(--day-g))] h-full w-[calc(var(--grid-w))]"
								>
									{#each timeLines as timeLine, i (timeLine.time.seconds)}
										<div
											class={cn(
												'absolute top-0 left-0 z-0 h-full w-1 -translate-x-1/2 rounded-full',
												timeLine.tier === 0 &&
													'bg-[oklch(from_var(--primary)_calc(l*0.8)_c_h/alpha)]',
												timeLine.tier === 1 &&
													'top-5 h-[calc(100%-1.25rem)] bg-[oklch(from_var(--primary)_calc(l*0.7)_c_h/alpha)]',
												timeLine.tier === null &&
													'top-10 h-[calc(100%-2.5rem)] bg-[oklch(from_var(--primary)_calc(l*0.7)_c_h/alpha)] opacity-40',
												i === 0 && 'translate-x-0',
												i === timeLines!.length - 1 && '-translate-x-full'
											)}
											style:left="{timeLine.x}px"
										></div>
										{#if timeLine.tier !== null}
											<p
												class={cn(
													'absolute z-1 w-8 rounded-sm text-center text-xs',
													timeLine.tier === 0
														? 'top-0 bg-[oklch(from_var(--primary)_calc(l*0.8)_c_h/alpha)]'
														: 'top-5 bg-[oklch(from_var(--primary)_calc(l*0.7)_c_h/alpha)]'
												)}
												style:left="{timeLine.labelLeft}px"
											>
												{timeLine.time.time}
											</p>
										{/if}
									{/each}
									{#if nowX !== null}
										<div
											class="absolute top-0 z-35 h-full w-0.5 -translate-x-1/2 bg-orange-500"
											style:left="{nowX}px"
										>
											<p
												class={cn(
													'absolute top-0 left-1/2 -translate-x-1/2 rounded-full bg-orange-500 px-1.5 text-xs font-semibold text-white',
													// keep the pill inside the grid at its edges
													nowX < NOW_PILL_HALF_PX && 'left-0 translate-x-0',
													nowX > gridWidth - NOW_PILL_HALF_PX && 'right-0 left-auto translate-x-0'
												)}
											>
												{clock.now.format('HH:mm')}
											</p>
										</div>
									{/if}
								</div>
							</div>
						</ScrollArea>
					{/if}
				</div>
			{/if}
		</main>
	</div>
</RequireConnection>
