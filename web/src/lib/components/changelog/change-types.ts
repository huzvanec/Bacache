import {
	BugOffIcon,
	GaugeIcon,
	IterationCcwIcon,
	ShieldCheckIcon,
	StarPlusIcon,
	WrenchIcon
} from '@lucide/svelte';
import type { Component } from 'svelte';
import type { ChangeType } from 'virtual:changelog';

interface ChangeTypeInfo {
	label: string;
	icon: Component<{ class?: string }>;
	/** Tailwind text color of the icon */
	color: string;
}

export const CHANGE_TYPES: Record<ChangeType, ChangeTypeInfo> = {
	feat: { label: 'Nové', icon: StarPlusIcon, color: 'text-emerald-400' },
	fix: { label: 'Oprava', icon: BugOffIcon, color: 'text-amber-400' },
	rework: { label: 'Přepracováno', icon: IterationCcwIcon, color: 'text-sky-400' },
	perf: { label: 'Rychlost', icon: GaugeIcon, color: 'text-violet-400' },
	security: { label: 'Bezpečnost', icon: ShieldCheckIcon, color: 'text-rose-400' },
	internal: { label: 'Interní', icon: WrenchIcon, color: 'text-muted-foreground' }
};
