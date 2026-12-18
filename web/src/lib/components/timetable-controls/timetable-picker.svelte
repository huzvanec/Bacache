<script lang="ts" module>
	import type { NamedEntity } from '$types/generic';
	import type { School } from '$types/school';
	import type { TimetableType } from '../../../routes/timetable/+page.svelte';

	export interface TimetablePickerProps {
		schools: School[] | null;
		schoolUuid: string | null;
		onSchoolChange: (uuid: string) => void;
		timetableType: TimetableType;
		onTypeChange: (type: TimetableType) => void;
		options: NamedEntity[] | null;
		value: string | null;
		onSelect: (uuid: string) => void;
		class?: string;
	}
</script>

<script lang="ts">
	import * as Field from '$lib/components/ui/field';
	import Skeleton from '$lib/components/ui/skeleton/skeleton.svelte';
	import { cn } from '$lib/utils';
	import EntityCommand from './entity-command.svelte';
	import SchoolSelect from './school-select.svelte';
	import TypeToggle, { TIMETABLE_TYPE_LABELS } from './type-toggle.svelte';

	const {
		schools,
		schoolUuid,
		onSchoolChange,
		timetableType,
		onTypeChange,
		options,
		value,
		onSelect,
		class: className
	}: TimetablePickerProps = $props();

	const id = $props.id();
</script>

<!-- Future options go here as new fields. -->
<Field.Group class={cn('min-h-0 gap-4', className)}>
	{#if schools && schools.length >= 2}
		<Field.Field>
			<Field.Label for="{id}-school">Škola</Field.Label>
			<SchoolSelect
				id="{id}-school"
				{schools}
				value={schoolUuid}
				onValueChange={onSchoolChange}
				class="w-full"
			/>
		</Field.Field>
	{/if}
	<Field.Field>
		<Field.Title id="{id}-type">Rozvrh</Field.Title>
		<TypeToggle
			value={timetableType}
			onValueChange={onTypeChange}
			aria-labelledby="{id}-type"
			class="w-full *:flex-1"
		/>
	</Field.Field>
	<Field.Field class="min-h-0 flex-1">
		<Field.Title id="{id}-entity">{TIMETABLE_TYPE_LABELS[timetableType]}</Field.Title>
		{#if options}
			<EntityCommand
				{timetableType}
				{options}
				{value}
				{onSelect}
				aria-labelledby="{id}-entity"
				class="min-h-0 flex-1 rounded-lg! border"
				listClass="max-h-none min-h-0 flex-1"
			/>
		{:else}
			<Skeleton class="min-h-0 flex-1" />
		{/if}
	</Field.Field>
</Field.Group>
