<script lang="ts" module>
	import { zkratkaDne } from '$lib/czech';
	import { isWholeClassLesson } from '$lib/deck';
	import { cn } from '$lib/utils';
	import dayjs from 'dayjs';
	import type { HTMLButtonAttributes } from 'svelte/elements';
	import * as Popover from '../ui/popover';
	import Separator from '../ui/separator/separator.svelte';

	export interface LessonProps extends Omit<HTMLButtonAttributes, 'style'> {
		lesson: Lesson;
		day: Day;
		timetable: Timetable;
		timetableType: TimetableType;
		parallelGroups: number;
		parallelGroupIndex: number;
		/** Always use the full row height, even for a lesson of a single partial group (lesson deck). */
		fullHeight?: boolean;
		adjacentLeft?: boolean;
		adjacentRight?: boolean;
	}

	const VERTICAL_MARGIN = 2; // px
	const HORIZONTAL_MARGIN = 0; // px
</script>

<script lang="ts">
	import ExpandingDetail from '../expanding-detail/expanding-detail.svelte';
	import type { ClassTimetable, Day, Lesson, Timetable } from '$types/timetable';
	import type { TimetableType } from '../../../routes/timetable/+page.svelte';

	const {
		class: className,
		lesson,
		day,
		timetable,
		parallelGroups = 1,
		parallelGroupIndex = 0,
		fullHeight = false,
		adjacentLeft = false,
		adjacentRight = false,
		timetableType,
		...restProps
	}: LessonProps = $props();

	const maxDaySeconds = $derived(
		(timetable.latest_end?.seconds ?? 0) - (timetable.earliest_start?.seconds ?? 0)
	);
	const relativeStartSeconds = $derived(
		lesson.start.seconds - (timetable.earliest_start?.seconds ?? 0)
	);
	const lessonSeconds = $derived(lesson.end.seconds - lesson.start.seconds);
	const wholeClass = $derived(
		timetableType === 'class' &&
			isWholeClassLesson(lesson, (timetable as ClassTimetable).class.abbreviation)
	);
	const heightPercentage = $derived.by<number>(() => {
		// pokud má pouze část třídy tuhle hodinu, ukaž pouze 50% výšky, aby to nevypadalo, že má celá třída
		const computed = 100 / parallelGroups;
		if (fullHeight || timetableType !== 'class' || parallelGroups > 1 || lesson.groups.length !== 1)
			return computed;

		return wholeClass ? computed : 50;
	});
	const topPercentage = $derived(heightPercentage * parallelGroupIndex);
	const leftPercentage = $derived((relativeStartSeconds / maxDaySeconds) * 100);
	const widthPercentage = $derived((lessonSeconds / maxDaySeconds) * 100);

	const cancelled = $derived(!lesson.room && !lesson.teacher && !lesson.subject);

	const dateJs = $derived(dayjs(day.date));

	const groupAbbrev = $derived.by<string | null>(() => {
		if (timetableType === 'class') {
			const classAbbrev = (timetable as ClassTimetable).class.abbreviation;
			return lesson.groups
				.map((group) => {
					if (!classAbbrev) return group.abbreviation;
					else return group.abbreviation?.replaceAll(classAbbrev, '').trim();
				})
				.join(', ');
		}
		if (timetableType === 'teacher' || timetableType === 'room') {
			const parts = lesson.groups.map((group) => group.abbreviation?.split(' '));
			if (parts.length > 1 && parts[0]![1] && parts.every((part) => part?.[1] === parts[0]![1])) {
				return parts[0]![1];
			}
			return lesson.groups.map((group) => group.abbreviation).join(', ');
		}
		throw Error(`Unsupported timetable type for group abbreviation: '${timetableType}'`);
	});
</script>

{#snippet wholeClassNote()}
	{#if wholeClass}<span class="text-muted-foreground">&nbsp;(celá třída)</span>{/if}
{/snippet}

<!-- The open card has the full border; the thinner shared sides are only on the tile. -->
<ExpandingDetail cardClass={cancelled ? 'bg-green-950/90' : 'bg-card/90'}>
	{#snippet tile({ open, ref })}
		<button
			type="button"
			{@attach ref}
			onclick={open}
			aria-label="{lesson.subject?.name}, {lesson.start.time}–{lesson.end.time}, {lesson.room
				?.abbreviation}"
			class={cn(
				'@container absolute z-10 flex cursor-pointer flex-col items-center justify-center border-2 border-foreground bg-card/80 hover:z-10 hover:bg-muted/80 hover:shadow-lg focus-visible:z-20 focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2 focus-visible:outline-none',
				adjacentLeft || 'rounded-l-lg',
				adjacentLeft && 'border-l',
				adjacentRight || 'rounded-r-lg',
				adjacentRight && 'border-r',
				cancelled && 'bg-green-950/80 hover:bg-green-900/80',
				className
			)}
			style:left="calc({leftPercentage}% + {HORIZONTAL_MARGIN}px)"
			style:top="calc({topPercentage}% + {VERTICAL_MARGIN}px)"
			style:height="calc({heightPercentage}% - {2 * VERTICAL_MARGIN}px)"
			style:width="calc({widthPercentage}% - {2 * HORIZONTAL_MARGIN}px)"
			{...restProps}
		>
			<span class="flex flex-col items-center justify-center gap-1">
				<span
					class={cn(
						'text-[calc(var(--fs))]/[calc(var(--fs))] font-bold',
						heightPercentage >= 100 / 2 && 'mt-2'
					)}
					style:--fs="calc(max(min(0.22cqmin * {heightPercentage}, 1.5rem), 0.5rem))"
				>
					{lesson.subject?.abbreviation}
				</span>
				{#if heightPercentage > 100 / 3}
					<span
						class="text-[calc(var(--fs))]/[calc(var(--fs))]"
						style:--fs="calc(max(min(0.15cqmin * {heightPercentage}, 0.8rem), 0.3rem))"
					>
						{lesson.teacher?.abbreviation}
					</span>
				{/if}
			</span>
			<span
				class={cn(
					'absolute top-2 left-2 text-[calc(var(--fs))]/[calc(var(--fs))]',
					heightPercentage <= 100 / 3 && 'top-1/2 -translate-y-1/2'
				)}
				style:--fs="calc(max(min(0.15cqmin * {heightPercentage}, 0.8rem), 0.4rem))"
			>
				{lesson.room?.abbreviation}
			</span>
			<span
				class={cn(
					'absolute top-2 right-2 max-w-1/2 overflow-hidden text-[calc(var(--fs))]/[calc(var(--fs))] text-nowrap text-ellipsis',
					heightPercentage <= 100 / 3 && 'top-1/2 -translate-y-1/2'
				)}
				style:--fs="calc(max(min(0.15cqmin * {heightPercentage}, 0.8rem), 0.4rem))"
			>
				{groupAbbrev}
			</span>
		</button>
	{/snippet}
	{#snippet detail()}
		<div class="flex flex-col text-center">
			<h1 class="text-xl font-black lg:text-3xl">{lesson.subject?.name}</h1>
			<h2 class="text-sm font-semibold lg:text-xl">
				{zkratkaDne(day.day_of_week)}
				{dateJs.date()}.{dateJs.month() + 1}. {lesson.start.time}–{lesson.end.time}
			</h2>
		</div>
		<div class="grid w-full grid-cols-3 gap-2 text-sm">
			<Separator class="col-span-3" />
			<p class="py-0.5">Skupin{lesson.groups.length === 1 ? 'a' : 'y'}:</p>
			<div class="col-span-2">
				{#each lesson.groups as group (group.uuid)}
					{#if group.name && group.name !== group.abbreviation}
						<!-- A popover, not a tooltip: tooltips never open on touch. Its portal is mounted before
						     the detail card moves to the end of the body, so it needs a higher z-index (z-60). -->
						<Popover.Root>
							<Popover.Trigger
								openOnHover
								openDelay={150}
								closeDelay={150}
								class="block cursor-help rounded-sm py-0.5 text-left underline decoration-muted-foreground decoration-dotted underline-offset-4 hover:decoration-foreground focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none"
							>
								{group.abbreviation || '?'}
							</Popover.Trigger>
							<Popover.Content
								side="top"
								collisionPadding={8}
								aria-label="Celý název skupiny"
								class="z-60 w-fit max-w-[min(20rem,calc(100vw-1rem))] px-3 py-1.5 wrap-break-word"
							>
								<p>{group.name}{@render wholeClassNote()}</p>
							</Popover.Content>
						</Popover.Root>
					{:else}
						<p class="py-0.5">{group.abbreviation}{@render wholeClassNote()}</p>
					{/if}
				{/each}
			</div>
			<Separator class="col-span-3" />
			<p>Vyučující:</p>
			<p class="col-span-2">{lesson.teacher?.name}</p>
			<Separator class="col-span-3" />
			<p>Místnost:</p>
			<p class="col-span-2 flex flex-wrap">
				<span>{lesson.room?.abbreviation}&nbsp;</span>
				{#if lesson.room?.name && lesson.room.name !== lesson.room.abbreviation}
					<span class="text-muted-foreground">{lesson.room.name}</span>
				{/if}
			</p>
			<Separator class="col-span-3" />
		</div>
	{/snippet}
</ExpandingDetail>
