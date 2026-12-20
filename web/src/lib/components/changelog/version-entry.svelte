<script lang="ts" module>
	const REPOSITORY_URL = 'https://github.com/huzvanec/Bacache';
</script>

<script lang="ts">
	import dayjs from '$lib/dayjs';
	import { cn } from '$lib/utils';
	import { ExternalLinkIcon } from '@lucide/svelte';
	import type { Version } from 'virtual:changelog';
	import { CHANGE_TYPES } from './change-types';
	import InlineContent from './inline-content.svelte';
	import VersionBadge from './version-badge.svelte';

	let { version, showInternal }: { version: Version; showInternal: boolean } = $props();

	const sections = $derived(
		version.sections
			.map(({ title, changes }) => ({
				title,
				changes: showInternal ? changes : changes.filter((c) => c.type !== 'internal')
			}))
			.filter(({ changes }) => changes.length > 0)
	);
	const onlyInternal = $derived(
		sections.length === 0 && version.sections.some(({ changes }) => changes.length > 0)
	);
</script>

<!-- The scroll margin keeps the heading under the mobile version bar (h-12) when scrolled to. -->
<section id={version.version} class="flex scroll-mt-12 flex-col gap-4 lg:scroll-mt-4">
	<div
		class="flex flex-wrap items-center gap-x-2 gap-y-1 bg-background py-2 max-lg:sticky max-lg:top-12 max-lg:z-10 sm:gap-x-3"
	>
		<h2 class="font-heading text-xl sm:text-2xl lg:text-3xl">{version.version}</h2>
		<VersionBadge {version} />
		<!-- One unit: on a narrow phone it wraps to its own line as a whole. -->
		{#if version.date}
			<span
				class="flex items-center gap-1.5 text-xs whitespace-nowrap text-muted-foreground sm:text-sm"
			>
				<time datetime={version.date}>{dayjs(version.date).format('D. M. YYYY')}</time>
				{#if version.commit}
					{@const short = version.commit.slice(0, 7)}
					<span aria-hidden="true">·</span>
					<a
						href="{REPOSITORY_URL}/tree/{version.commit}"
						rel="external noopener"
						target="_blank"
						class="-my-1 inline-flex items-center gap-1 rounded-sm py-1 font-mono underline-offset-4 hover:text-foreground hover:underline"
						aria-label="Commit {short} verze {version.version} na GitHubu"
						title="Zdrojový kód verze {version.version} na GitHubu"
					>
						{short}
						<ExternalLinkIcon class="size-3" />
					</a>
				{/if}
			</span>
		{/if}
	</div>

	{#if version.summary}
		<blockquote class="rounded-r-lg border-l-4 border-accent bg-accent/20 px-4 py-3">
			<InlineContent content={version.summary} />
		</blockquote>
	{/if}

	{#each sections as section, i (i)}
		<div class="flex flex-col gap-3">
			{#if section.title}
				<h3 class="text-lg font-semibold"><InlineContent content={section.title} /></h3>
			{/if}
			<ul class="flex flex-col gap-3">
				{#each section.changes as change, j (j)}
					{@const { label, icon: Icon, color } = CHANGE_TYPES[change.type]}
					<li class="flex gap-3">
						<span role="img" aria-label={label} title={label} class="h-6 shrink-0 py-0.5">
							<Icon class={cn('size-5', color)} />
						</span>
						<div class="min-w-0 flex-1 wrap-anywhere">
							<p><InlineContent content={change.content} /></p>
							{#if change.children.length}
								<ul class="mt-1 list-disc pl-5 text-muted-foreground">
									{#each change.children as child, k (k)}
										<li><InlineContent content={child} /></li>
									{/each}
								</ul>
							{/if}
						</div>
					</li>
				{/each}
			</ul>
		</div>
	{/each}

	{#if onlyInternal}
		<p class="text-muted-foreground">Pouze interní změny.</p>
	{/if}
</section>
