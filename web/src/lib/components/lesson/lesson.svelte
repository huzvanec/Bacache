<script lang="ts" module>
	import { zkratkaDne } from '$lib/czech';
	import { portal } from '$lib/portal';
	import { cn } from '$lib/utils';
	import dayjs from 'dayjs';
	import { tick } from 'svelte';
	import type { HTMLButtonAttributes } from 'svelte/elements';
	import Separator from '../ui/separator/separator.svelte';

	export interface LessonProps extends Omit<HTMLButtonAttributes, 'style'> {
		lesson: Lesson;
		day: Day;
		timetable: Timetable;
		timetableType: TimetableType;
		parallelGroups: number;
		parallelGroupIndex: number;
		adjacentLeft?: boolean;
		adjacentRight?: boolean;
	}

	const VERTICAL_MARGIN = 2; // px
	const HORIZONTAL_MARGIN = 0; // px
	const DETAIL_DURATION = 300; // ms
</script>

<script lang="ts">
	import { XIcon } from '@lucide/svelte';
	import Button from '../ui/button/button.svelte';
	import type { ClassTimetable, Day, Lesson, Timetable } from '$types/timetable';
	import type { TimetableType } from '../../../routes/timetable/+page.svelte';

	const {
		class: className,
		lesson,
		day,
		timetable,
		parallelGroups = 1,
		parallelGroupIndex = 0,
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
	const heightPercentage = $derived.by<number>(() => {
		// pokud má pouze část třídy tuhle hodinu, ukaž pouze 50% výšky, aby to nevypadalo, že má celá třída
		const computed = 100 / parallelGroups;
		if (timetableType !== 'class' || parallelGroups > 1 || lesson.groups.length !== 1)
			return computed;

		const classAbbrev = (timetable as ClassTimetable).class.abbreviation;
		if (lesson.groups[0]!.abbreviation === classAbbrev) return computed;
		else return 50;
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

	let ref = $state<HTMLButtonElement>(null!);
	let preOpen = $state<{ x: number; y: number; w: number; h: number } | null>(null);
	let openStart = $state<boolean>(false);
	let openFinish = $state<boolean>(false);

	async function openLessonDetail() {
		if (preOpen || openStart || openFinish) return;

		const rect = ref.getBoundingClientRect();
		preOpen = {
			x: rect.x,
			y: rect.y,
			w: rect.width,
			h: rect.height
		};
		await tick();
		requestAnimationFrame(() => {
			openStart = true;
			setTimeout(() => {
				openFinish = true;
			}, DETAIL_DURATION);
		});
	}

	async function closeLessonDetail() {
		if (!preOpen || !openStart || !openFinish) return;

		openFinish = false;
		openStart = false;
		await tick();
		setTimeout(() => {
			preOpen = null;
		}, DETAIL_DURATION);
	}

	function handleKeydown(e: KeyboardEvent) {
		if (e.key !== 'Escape') return;
		closeLessonDetail();
	}
</script>

<svelte:window onkeydown={handleKeydown} />

<div
	use:portal
	onclick={closeLessonDetail}
	role="presentation"
	class={cn(
		'fixed top-0 left-0 z-40 size-full bg-secondary/10 opacity-0 backdrop-blur-lg ease-[cubic-bezier(0.2,0.8,0.2,1)]',
		openStart && 'opacity-100',
		preOpen || 'pointer-events-none'
	)}
	style="transition-duration: {DETAIL_DURATION}ms;"
></div>

{#if preOpen}
	<div
		use:portal
		class={cn(
			'fixed z-50 border-2 border-foreground bg-card/90 transition-all ease-[cubic-bezier(0.2,0.8,0.2,1)]',
			openStart &&
				'top-1/2! left-1/2! h-80! min-h-80! w-1/2! max-w-150! min-w-80! -translate-1/2 rounded-lg',
			adjacentLeft || 'rounded-l-lg',
			adjacentLeft && 'border-l',
			adjacentRight || 'rounded-r-lg',
			adjacentRight && 'border-r',
			cancelled && 'bg-green-950/90'
		)}
		style:transition-duration="{DETAIL_DURATION}ms"
		style:left="{preOpen.x}px"
		style:top="{preOpen.y}px"
		style:width="{preOpen.w}px"
		style:min-width="{preOpen.w}px"
		style:max-width="{preOpen.w}px"
		style:height="{preOpen.h}px"
		style:min-height="{preOpen.h}px"
		style:max-height="{preOpen.h}px"
	>
		<div
			class={cn(
				'relative flex size-full flex-col items-center justify-center gap-4 px-8 opacity-0 transition-opacity duration-100',
				openFinish && 'opacity-100'
			)}
		>
			<Button
				class="absolute top-1 right-1"
				size="icon-lg"
				variant="ghost"
				onclick={closeLessonDetail}
			>
				<XIcon />
			</Button>
			<div class="flex flex-col text-center">
				<h1 class="text-xl font-black lg:text-3xl">{lesson.subject?.name}</h1>
				<h2 class="text-sm font-semibold lg:text-xl">
					{zkratkaDne(day.day_of_week)}
					{dateJs.date()}.{dateJs.month() + 1}. {lesson.start.time}–{lesson.end.time}
				</h2>
			</div>
			<div class="grid w-full grid-cols-3 gap-2 text-sm">
				<Separator class="col-span-3" />
				<p>Skupin{lesson.groups.length === 1 ? 'a' : 'y'}:</p>
				<div class="col-span-2">
					{#each lesson.groups as group (group.uuid)}
						<p>{group.abbreviation}</p>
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
		</div>
	</div>
{:else if !openStart && !openFinish}
	<button
		type="button"
		bind:this={ref}
		onclick={openLessonDetail}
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
{/if}
