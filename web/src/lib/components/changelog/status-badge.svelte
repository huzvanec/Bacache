<script lang="ts" module>
	const COLORS = {
		green: 'bg-green-500/15 text-green-400',
		orange: 'bg-orange-500/15 text-orange-400',
		muted: 'bg-muted text-muted-foreground'
	} as const;

	export interface StatusBadgeProps {
		text: string;
		color: keyof typeof COLORS;
	}
</script>

<script lang="ts">
	import { Badge } from '$lib/components/ui/badge';

	let { text, color }: StatusBadgeProps = $props();
</script>

<Badge class={COLORS[color]}>{text}</Badge>
