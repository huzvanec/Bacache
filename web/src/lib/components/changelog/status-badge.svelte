<script lang="ts" module>
	const COLORS = {
		green: 'bg-green-500/15 text-green-400',
		orange: 'bg-orange-500/15 text-orange-400',
		muted: 'bg-muted text-muted-foreground'
	} as const;

	export interface StatusBadgeProps {
		text: string;
		color: keyof typeof COLORS;
		class?: string;
	}
</script>

<script lang="ts">
	import { Badge } from '$lib/components/ui/badge';
	import { cn } from '$lib/utils';

	let { text, color, class: className }: StatusBadgeProps = $props();
</script>

<Badge class={cn(COLORS[color], className)}>{text}</Badge>
