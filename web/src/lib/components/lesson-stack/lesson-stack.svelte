<script lang="ts" module>
	import { paralelniHodiny, zkratkaDne } from '$lib/czech';
	import { cn } from '$lib/utils';
	import dayjs from 'dayjs';

	export interface LessonStackProps {
		/** One time window of `Day.lessons`: parallel rows of lessons in sequence. */
		parallelGroups: Lesson[][];
		day: Day;
		timetable: Timetable;
	}

	// Same geometry as a lesson (see lesson.svelte).
	const VERTICAL_MARGIN = 2; // px
	// Offset of each card behind the front one, up and to the right.
	const PILE_OFFSET = 4; // px
	// Subject abbreviations shown on the tile before `+K`.
	const MAX_SUBJECTS = 3;

	function compareLessons(a: Lesson, b: Lesson): number {
		return (
			a.start.seconds - b.start.seconds ||
			(a.subject?.abbreviation ?? '').localeCompare(b.subject?.abbreviation ?? '', 'cs')
		);
	}
</script>

<script lang="ts">
	import ExpandingDetail from '../expanding-detail/expanding-detail.svelte';
	import type { Day, Lesson, Timetable } from '$types/timetable';

	const { parallelGroups, day, timetable }: LessonStackProps = $props();

	const lessons = $derived(parallelGroups.flat().toSorted(compareLessons));
	const start = $derived(
		lessons.reduce(
			(min, lesson) => (lesson.start.seconds < min.seconds ? lesson.start : min),
			lessons[0]!.start
		)
	);
	const end = $derived(
		lessons.reduce(
			(max, lesson) => (lesson.end.seconds > max.seconds ? lesson.end : max),
			lessons[0]!.end
		)
	);

	const maxDaySeconds = $derived(
		(timetable.latest_end?.seconds ?? 0) - (timetable.earliest_start?.seconds ?? 0)
	);
	const leftPercentage = $derived(
		((start.seconds - (timetable.earliest_start?.seconds ?? 0)) / maxDaySeconds) * 100
	);
	const widthPercentage = $derived(((end.seconds - start.seconds) / maxDaySeconds) * 100);

	const subjectsLabel = $derived.by<string>(() => {
		const subjects = [
			...new Set(lessons.map((lesson) => lesson.subject?.abbreviation).filter((abbrev) => !!abbrev))
		];
		const shown = subjects.slice(0, MAX_SUBJECTS).join(' · ');
		const rest = subjects.length - MAX_SUBJECTS;
		return rest > 0 ? `${shown} +${rest}` : shown;
	});

	const dateJs = $derived(dayjs(day.date));
</script>

<ExpandingDetail
	cardClass="rounded-lg bg-card/90"
	expandedClass="h-[min(36rem,85svh)]! min-h-[min(36rem,85svh)]! w-1/2! max-w-150! min-w-80!"
	contentClass="justify-start gap-3 px-4 pt-6 pb-4 lg:px-6"
>
	{#snippet tile({ open, ref })}
		<button
			type="button"
			{@attach ref}
			onclick={open}
			aria-label="{paralelniHodiny(lessons.length)}, {start.time}–{end.time}"
			class="group absolute z-10 cursor-pointer rounded-lg hover:z-10 focus-visible:z-20 focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2 focus-visible:outline-none"
			style:left="{leftPercentage}%"
			style:width="{widthPercentage}%"
			style:top="{VERTICAL_MARGIN}px"
			style:bottom="{VERTICAL_MARGIN}px"
		>
			<!-- Back cards of the pile, each offset up and to the right; all inside the tile. -->
			<span
				class="absolute rounded-lg border-2 border-foreground/40 bg-background/60"
				style:inset="0 0 {2 * PILE_OFFSET}px {2 * PILE_OFFSET}px"
			></span>
			<span
				class="absolute rounded-lg border-2 border-foreground/70 bg-muted/60"
				style:inset="{PILE_OFFSET}px"
			></span>
			<span
				class="absolute flex items-center justify-center rounded-lg border-2 border-foreground bg-card/80 px-2 group-hover:bg-muted/80 group-hover:shadow-lg"
				style:inset="{2 * PILE_OFFSET}px {2 * PILE_OFFSET}px 0 0"
			>
				<span
					class="absolute top-1 right-1 rounded-full bg-foreground px-1.5 text-xs/4 font-bold text-background"
				>
					×{lessons.length}
				</span>
				<span class="min-w-0 truncate text-sm font-bold lg:text-base">{subjectsLabel}</span>
			</span>
		</button>
	{/snippet}
	{#snippet detail()}
		<div class="flex flex-col text-center">
			<h1 class="text-xl font-black lg:text-3xl">{paralelniHodiny(lessons.length)}</h1>
			<h2 class="text-sm font-semibold lg:text-xl">
				{zkratkaDne(day.day_of_week)}
				{dateJs.date()}.{dateJs.month() + 1}. {start.time}–{end.time}
			</h2>
		</div>
		<ul class="flex min-h-0 w-full flex-1 flex-col gap-2 overflow-y-auto overscroll-contain">
			{#each lessons as lesson, index (index)}
				{@const cancelled = !lesson.room && !lesson.teacher && !lesson.subject}
				<li
					class={cn(
						'flex flex-col gap-0.5 rounded-md border border-foreground/30 bg-card/60 px-3 py-2 text-sm',
						cancelled && 'border-green-900 bg-green-950/80'
					)}
				>
					<div class="flex items-baseline justify-between gap-2">
						<p class="min-w-0">
							{#if cancelled}
								<span class="font-bold">Odpadá</span>
							{:else}
								<span class="font-bold">{lesson.subject?.abbreviation}</span>
								{lesson.subject?.name}
							{/if}
						</p>
						<span class="shrink-0 tabular-nums">{lesson.start.time}–{lesson.end.time}</span>
					</div>
					<div class="flex flex-wrap gap-x-3">
						{#if lesson.teacher}
							<span>{lesson.teacher.name}</span>
						{/if}
						{#if lesson.room}
							<span>
								{lesson.room.abbreviation}
								{#if lesson.room.name && lesson.room.name !== lesson.room.abbreviation}
									<span class="text-muted-foreground">{lesson.room.name}</span>
								{/if}
							</span>
						{/if}
						{#if lesson.groups.length > 0}
							<span>{lesson.groups.map((group) => group.abbreviation).join(', ')}</span>
						{/if}
					</div>
				</li>
			{/each}
		</ul>
	{/snippet}
</ExpandingDetail>
