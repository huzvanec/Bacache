<script lang="ts">
	import type { Inline } from 'virtual:changelog';
	import InlineContent from './inline-content.svelte';

	let { content }: { content: Inline[] } = $props();
</script>

{#each content as part, i (i)}
	{#if part.type === 'text'}
		{part.text}
	{:else if part.type === 'strong'}
		<strong class="font-semibold"><InlineContent content={part.children} /></strong>
	{:else if part.type === 'em'}
		<em><InlineContent content={part.children} /></em>
	{:else if part.type === 'code'}
		<code class="rounded-sm bg-muted px-1 py-0.5 font-mono text-[0.9em]">{part.text}</code>
	{:else if part.type === 'link'}
		<a
			href={part.href}
			rel="external noopener"
			target="_blank"
			class="underline underline-offset-4 hover:text-muted-foreground"
		>
			<InlineContent content={part.children} />
		</a>
	{:else}
		<br />
	{/if}
{/each}
