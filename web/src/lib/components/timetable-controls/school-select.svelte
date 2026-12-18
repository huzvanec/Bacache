<script lang="ts" module>
	import type { School } from '$types/school';

	export interface SchoolSelectProps {
		schools: School[];
		value: string | null;
		onValueChange: (uuid: string) => void;
		id?: string;
		class?: string;
	}
</script>

<script lang="ts">
	import * as Select from '$lib/components/ui/select';
	import { cn } from '$lib/utils';

	const { schools, value, onValueChange, id, class: className }: SchoolSelectProps = $props();

	const schoolName = $derived(schools.find((s) => s.uuid === value)?.name ?? '...');
</script>

<Select.Root type="single" value={value ?? undefined} {onValueChange}>
	<Select.Trigger {id} class={cn('min-w-0', className)}>
		<span class="min-w-0 truncate">{schoolName}</span>
	</Select.Trigger>
	<Select.Content class="max-w-[calc(100vw-1rem)]">
		{#each schools as school (school.uuid)}
			<Select.Item value={school.uuid} label={school.name}>
				<!-- long names wrap instead of being cut off -->
				<span class="min-w-0 break-words whitespace-normal">{school.name}</span>
			</Select.Item>
		{/each}
	</Select.Content>
</Select.Root>
