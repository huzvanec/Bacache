<script lang="ts" module>
	import type { NamedEntity } from '$types/generic';
	import type { TimetableType } from '../../../routes/timetable/+page.svelte';

	export interface EntityCommandProps {
		timetableType: TimetableType;
		options: NamedEntity[];
		value: string | null;
		onSelect: (uuid: string) => void;
		class?: string;
		listClass?: string;
		'aria-labelledby'?: string;
	}
</script>

<script lang="ts">
	import * as Command from '$lib/components/ui/command';
	import { cn } from '$lib/utils';
	import { CheckIcon } from '@lucide/svelte';

	const {
		timetableType,
		options,
		value,
		onSelect,
		class: className,
		listClass,
		...restProps
	}: EntityCommandProps = $props();
</script>

<Command.Root class={className} {...restProps}>
	<Command.Input placeholder="Vyhledat..." />
	<Command.List class={listClass}>
		<Command.Empty>Nenalezeno.</Command.Empty>
		<Command.Group value="frame">
			{#each options as entity (entity.uuid)}
				<Command.Item
					value={`${entity.abbreviation}-${entity.name}`}
					onSelect={() => onSelect(entity.uuid)}
				>
					<CheckIcon class={cn(value !== entity.uuid && 'text-transparent!')} />
					{#if timetableType === 'teacher'}
						{entity.name}
					{:else if timetableType === 'room'}
						{entity.abbreviation}
						{#if entity.name && entity.name !== entity.abbreviation}
							<span class="text-muted-foreground">{entity.name}</span>
						{/if}
					{:else}
						{entity.abbreviation}
					{/if}
				</Command.Item>
			{/each}
		</Command.Group>
	</Command.List>
</Command.Root>
