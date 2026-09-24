<script lang="ts" module>
	import { toast } from 'svelte-sonner';

	const timetableTypes = ['class', 'teacher', 'room'] as const;
	const MIN_DATA_AGE_MINUTES = 15;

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
			switch (opts.timetableType) {
				case 'class':
					return await api
						.get(`/classes/${opts.uuid}/timetable/actual/${dateStr}?update=${opts.update ?? false}`)
						.json<Timetable>();
			}
			throw Error('Unsupported timetable type: ' + opts.timetableType);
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
			}
			return undefined;
		}

		if (timetable.bakalari_online === false) {
			bakalariOfflineToast();
		}

		return timetable;
	}

	function buildDataAgeMessage(ageMinutes: number) {
		if (ageMinutes === 0) return 'Data jsou aktuální';
		const hours = Math.floor(ageMinutes / 60);
		const minutes = ageMinutes - hours * 60;
		return `Data jsou stará ${hours ? hodiny4pad(hours) + ' a ' : ''} ${minuty4pad(minutes)}`;
	}
</script>

<script lang="ts">
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { api, isAuthenticated } from '$lib/api.svelte';
	import Header from '$lib/components/header/header.svelte';
	import Button from '$lib/components/ui/button/button.svelte';
	import * as Command from '$lib/components/ui/command';
	import * as Popover from '$lib/components/ui/popover';
	import Skeleton from '$lib/components/ui/skeleton/skeleton.svelte';
	import * as Tabs from '$lib/components/ui/tabs';
	import { cn } from '$lib/utils';
	import {
		CheckIcon,
		ChevronLeftIcon,
		ChevronRightIcon,
		ChevronsUpDownIcon,
		RotateCwFadingClockIcon
	} from '@lucide/svelte';
	import { onMount, tick, untrack } from 'svelte';

	import { page } from '$app/state';
	import type { ResolvedPathname } from '$app/types';
	import Lesson from '$lib/components/lesson/lesson.svelte';
	import Loading from '$lib/components/loading/loading.svelte';
	import RequireConnection from '$lib/components/require-connection/require-connection.svelte';
	import * as ButtonGroup from '$lib/components/ui/button-group';
	import ScrollArea from '$lib/components/ui/scroll-area/scroll-area.svelte';
	import { hodiny4pad, minuty4pad, zkratkaDne } from '$lib/czech';
	import dayjs, { queryToWeek, weekToQuery } from '$lib/dayjs';
	import { asSafeReturnUrl } from '$lib/return';
	import type { Class, DayTime, Timetable } from '$types/timetable';
	import { HTTPError } from 'ky';
	import { RETURN_QUERY_KEY } from '../login/+page.svelte';

	async function fetchClasses(): Promise<Class[]> {
		if (!(await isAuthenticated())) {
			const login = new URL(resolve('/login'), window.location.origin);
			login.searchParams.set(RETURN_QUERY_KEY, asSafeReturnUrl(window.location.href));

			// eslint-disable-next-line svelte/no-navigation-without-resolve
			goto(login);
			return [];
		}

		const classes = await api.get('/classes').json<Class[]>();
		classes.sort((a, b) => a.abbreviation!.localeCompare(b.abbreviation!));

		if (!comboValue) comboValue = classes[0].uuid;

		return classes;
	}

	let timetableType = $state<TimetableType>('class');

	let comboOpen = $state<boolean>(false);
	let comboValue = $state<string | null>(null);
	let comboTriggerRef = $state<HTMLButtonElement>(null!);

	onMount(async () => {
		for (const type of timetableTypes) {
			if (page.url.searchParams.has(type)) {
				timetableType = type;
				comboValue = page.url.searchParams.get(type);
				break;
			}
		}

		const weekQuery = page.url.searchParams.get('w');
		if (weekQuery) selectedDate = queryToWeek(weekQuery);
	});

	$effect(() => {
		if (!comboValue) return;
		(async () => {
			timetable = null;
			timetable = await fetchTimetable({
				date: selectedDate,
				uuid: comboValue,
				timetableType: timetableType,
				update: false
			});
		})();
	});

	$effect(() => {
		const type = timetableType;
		const value = comboValue;
		const selectedDayJs = selectedDate;

		untrack(() => {
			// eslint-disable-next-line svelte/prefer-svelte-reactivity
			const params = new URLSearchParams(page.url.searchParams);
			timetableTypes.forEach((t) => params.delete(t));
			if (value) params.set(type, value);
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

	function closeAndFocusTrigger() {
		comboOpen = false;
		tick().then(() => {
			comboTriggerRef.focus();
		});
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
		timetable ? dayjs().diff(dayjs(timetable.data_time_stamp), 'minute') : null
	);

	const timeLines = $derived.by(() => {
		if (!timetable) return null;
		const times = new Map<number, DayTime>();
		timetable.days
			.flatMap((day) => day.lessons)
			.flatMap((lessonGroup) => lessonGroup)
			.flatMap((studentGroups) => studentGroups)
			.flatMap((lessons) => lessons)
			.forEach((lesson) => {
				times.getOrInsert(lesson.start.seconds, lesson.start);
				times.getOrInsert(lesson.end.seconds, lesson.end);
			});
		return times
			.values()
			.toArray()
			.sort((a, b) => a.seconds - b.seconds);
	});
</script>

<RequireConnection>
	<div class="absolute top-0 left-0 flex h-full w-full flex-col overflow-clip">
		<Header />
		<main class="flex min-h-0 flex-1 flex-col">
			<div class="flex min-h-0 w-full flex-col justify-between gap-2 p-2 lg:flex-row">
				<Tabs.Root
					bind:value={timetableType}
					class="flex w-full! flex-row! justify-between lg:justify-start"
				>
					<Tabs.List class="w-full max-w-50">
						<Tabs.Trigger value="class">Třida</Tabs.Trigger>
						<Tabs.Trigger value="teacher" disabled>Vyučující</Tabs.Trigger>
						<Tabs.Trigger value="room" disabled>Místnost</Tabs.Trigger>
					</Tabs.List>
					<Tabs.Content value="class" class="w-35 flex-none">
						{#await fetchClasses()}
							<Skeleton class="h-8 w-full" />
						{:then classes}
							{@const comboSelected = classes.find((f) => f.uuid === comboValue)?.abbreviation}
							<Popover.Root bind:open={comboOpen}>
								<Popover.Trigger bind:ref={comboTriggerRef}>
									{#snippet child({ props })}
										<Button
											{...props}
											variant="outline"
											class="w-full justify-between"
											role="combobox"
										>
											{comboSelected || '...'}
											<ChevronsUpDownIcon class="opacity-50" />
										</Button>
									{/snippet}
								</Popover.Trigger>
								<Popover.Content class="w-35 p-0">
									<Command.Root value={classes[0].uuid}>
										<Command.Input placeholder="Vyhledat..." />
										<Command.List>
											<Command.Empty>Nenalezeno.</Command.Empty>
											<Command.Group value="frame">
												{#each classes as clazz (clazz.uuid)}
													<Command.Item
														value={`${clazz.abbreviation}`}
														onSelect={() => {
															comboValue = clazz.uuid;
															closeAndFocusTrigger();
														}}
													>
														<CheckIcon
															class={cn(comboValue !== clazz.uuid && 'text-transparent!')}
														/>
														{clazz.abbreviation}
													</Command.Item>
												{/each}
											</Command.Group>
										</Command.List>
									</Command.Root>
								</Popover.Content>
							</Popover.Root>
						{:catch}
							<Skeleton class="h-8 w-full" />
						{/await}
					</Tabs.Content>
				</Tabs.Root>
				<div class="flex justify-between gap-2">
					<ButtonGroup.Root class="flex w-50 lg:w-min">
						<Button variant="outline" onclick={previousWeek}><ChevronLeftIcon /></Button>
						<Button class="flex-1" variant="outline" onclick={() => (selectedDate = dayjs())}>
							<span class="hidden lg:inline">Týden</span>
							<span>{selectedDate.isoWeek()}/{selectedDate.isoWeekYear()}</span>
						</Button>
						<Button variant="outline" onclick={nextWeek}>
							<ChevronRightIcon />
						</Button>
					</ButtonGroup.Root>
					{#if comboValue}
						<Button
							variant="outline"
							class="w-35"
							disabled={dataAgeMinutes === null || dataAgeMinutes <= MIN_DATA_AGE_MINUTES}
							onclick={async () => {
								timetable = null;
								timetable = await fetchTimetable({
									date: selectedDate,
									timetableType: timetableType,
									uuid: comboValue!,
									update: true
								});
							}}
						>
							<RotateCwFadingClockIcon />
							Aktualizovat
						</Button>
					{:else}
						<Skeleton class="h-8 w-45" />
					{/if}
				</div>
			</div>
			<div class="relative flex min-h-0 w-full flex-1 flex-col bg-secondary/90">
				{#if timetable === null}
					<div class="flex size-full items-center justify-center">
						<Loading sizePx={160} />
					</div>
				{:else if timetable === undefined}
					<div
						class="flex size-full flex-col items-center justify-center gap-1 text-gray-400 lg:gap-2"
					>
						<h1 class="text-lg font-bold lg:text-3xl">Tenhle rozvrh bohužel nemáme ˘︿˘</h1>
						<p>Zkuste to znovu později</p>
					</div>
				{:else}
					{@const maxDaySeconds = timetable.latest_end.seconds - timetable.earliest_start.seconds}
					{@const dataAgeMinutes = dayjs().diff(dayjs(timetable.data_time_stamp), 'minute')}
					<p class={cn('m-1 text-sm lg:text-base', dataAgeMinutes >= 60 && 'text-red-500')}>
						{buildDataAgeMessage(dataAgeMinutes)}
					</p>
					<ScrollArea orientation="both" class="h-full min-h-0 min-w-0 flex-1">
						<div style:--day-w="40px" style:--day-g="8px" class="relative flex h-full flex-col">
							<!-- Hlavičkový řádek -->
							<div class="flex h-10 shrink-0 gap-[calc(var(--day-g))]">
								<div
									class="sticky left-0 z-40 min-w-[calc(var(--day-w))] rounded-tr-lg border-b-2 border-card bg-card/50 backdrop-blur-sm"
								></div>
							</div>

							<div class="flex h-full flex-col">
								{#each timetable.days as day (day.date)}
									{@const date = dayjs(day.date)}
									<div
										class="relative flex h-1/6 max-w-[calc(var(--timetable-max-w))] min-w-300 flex-1 items-center gap-[calc(var(--day-g))]"
									>
										<div
											class="sticky left-0 z-40 flex h-full min-w-[calc(var(--day-w))] flex-col items-center justify-center border-b-2 border-card bg-card/50 backdrop-blur-sm"
										>
											<h1 class="font-bold">{zkratkaDne(day.day_of_week)}</h1>
											<p>{date.date()}.{date.month() + 1}.</p>
										</div>
										<div class="relative z-30 flex h-5/6 max-h-35 min-h-20 flex-1">
											{#if day.lessons.length != 0}
												{#each day.lessons as parallelGroups (parallelGroups[0][0].start.seconds)}
													{#each parallelGroups as lessonGroup, parallelGroupIndex (parallelGroupIndex)}
														{#each lessonGroup as lesson, index (`${lesson.start.time}-${index}`)}
															<Lesson
																{timetable}
																{lesson}
																{day}
																parallelGroups={parallelGroups.length}
																{parallelGroupIndex}
																adjacentLeft={index > 0}
																adjacentRight={index < lessonGroup.length - 1}
															/>
														{/each}
													{/each}
												{/each}
											{/if}
										</div>
									</div>
								{/each}
							</div>
							<div
								class="absolute left-[calc(var(--day-w)+var(--day-g))] h-full w-[calc(100%-var(--day-w)-var(--day-g))]"
							>
								<div class="relative size-full">
									{#each timeLines as timeLine, i (timeLine.seconds)}
										{@const relativeStartSeconds =
											timeLine.seconds - timetable.earliest_start.seconds}
										{@const leftPercentage = (relativeStartSeconds / maxDaySeconds) * 100}
										<div
											class={cn(
												'absolute top-0 left-0 z-0 h-full w-1 -translate-x-1/2 rounded-full text-inherit odd:bg-[oklch(from_var(--primary)_calc(l*0.8)_c_h/alpha)] even:top-5 even:h-[calc(100%-1.25rem)] even:bg-[oklch(from_var(--primary)_calc(l*0.7)_c_h/alpha)]',
												i === 0 && 'translate-x-0',
												i === timeLines!.length - 1 && '-translate-x-full'
											)}
											style="left: {leftPercentage}%;"
										>
											<p
												class={cn(
													'p-0.4 absolute z-50 -translate-x-1/2 rounded-sm bg-inherit text-xs text-inherit',
													i === 0 && 'translate-x-0',
													i === timeLines!.length - 1 && '-translate-x-full'
												)}
											>
												{timeLine.time}
											</p>
										</div>
									{/each}
								</div>
							</div>
						</div>
					</ScrollArea>
				{/if}
			</div>
		</main>
	</div>
</RequireConnection>
