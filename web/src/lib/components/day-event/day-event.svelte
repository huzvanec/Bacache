<script lang="ts" module>
	import { zkratkaDne } from '$lib/czech';
	import dayjs from 'dayjs';

	export interface DayEventProps {
		day: Day;
	}

	// Same geometry as a lesson (see lesson.svelte).
	const VERTICAL_MARGIN = 2; // px
</script>

<script lang="ts">
	import ExpandingDetail from '../expanding-detail/expanding-detail.svelte';
	import type { Day } from '$types/timetable';

	const { day }: DayEventProps = $props();

	const dateJs = $derived(dayjs(day.date));
</script>

<ExpandingDetail cardClass="rounded-lg bg-purple-950/90">
	{#snippet tile({ open, ref })}
		<button
			type="button"
			{@attach ref}
			onclick={open}
			aria-label="{day.day_description}, {zkratkaDne(
				day.day_of_week
			)} {dateJs.date()}.{dateJs.month() + 1}."
			class="absolute inset-x-0 z-10 flex cursor-pointer items-center justify-start overflow-hidden rounded-lg border-2 border-foreground bg-purple-950/80 px-4 hover:bg-purple-900/80 hover:shadow-lg focus-visible:z-20 focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2 focus-visible:outline-none"
			style:top="{VERTICAL_MARGIN}px"
			style:bottom="{VERTICAL_MARGIN}px"
		>
			<span class="truncate font-bold lg:text-lg">{day.day_description}</span>
		</button>
	{/snippet}
	{#snippet detail()}
		<div class="flex flex-col text-center">
			<h1 class="text-xl font-black lg:text-3xl">{day.day_description}</h1>
			<h2 class="text-sm font-semibold lg:text-xl">
				{zkratkaDne(day.day_of_week)}
				{dateJs.date()}.{dateJs.month() + 1}.
			</h2>
		</div>
	{/snippet}
</ExpandingDetail>
