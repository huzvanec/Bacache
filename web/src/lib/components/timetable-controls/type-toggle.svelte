<script lang="ts" module>
	import type { TimetableType } from '../../../routes/timetable/+page.svelte';

	export const TIMETABLE_TYPE_LABELS: Record<TimetableType, string> = {
		class: 'Třída',
		teacher: 'Vyučující',
		room: 'Místnost'
	};

	export interface TypeToggleProps {
		value: TimetableType;
		onValueChange: (type: TimetableType) => void;
		class?: string;
		'aria-labelledby'?: string;
	}
</script>

<script lang="ts">
	import * as ToggleGroup from '$lib/components/ui/toggle-group';

	const { value, onValueChange, class: className, ...restProps }: TypeToggleProps = $props();

	// The group never shows an empty value: deselecting the active item is ignored.
	function getValue() {
		return value;
	}

	function setValue(newValue: string) {
		if (newValue) onValueChange(newValue as TimetableType);
	}
</script>

<ToggleGroup.Root
	type="single"
	variant="outline"
	bind:value={getValue, setValue}
	class={className}
	{...restProps}
>
	{#each Object.entries(TIMETABLE_TYPE_LABELS) as [type, label] (type)}
		<ToggleGroup.Item value={type}>{label}</ToggleGroup.Item>
	{/each}
</ToggleGroup.Root>
