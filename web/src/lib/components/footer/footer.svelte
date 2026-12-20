<script lang="ts">
	import { resolve } from '$app/paths';
	import StatusBadge from '$lib/components/changelog/status-badge.svelte';

	const { branch, commit, tag, dirty } = __BUILD_INFO__;
	const build = `Bacache/${branch}@${commit}${tag ? ` [${tag}]` : ''}`;
</script>

<footer
	class="flex w-full flex-col items-center justify-between gap-10 rounded-t-lg bg-accent/20 p-5 text-sm md:flex-row"
>
	<div class="flex flex-row items-center gap-5">
		<a href={resolve('/')} class="font-heading text-5xl text-shadow-accent text-shadow-lg"> B </a>
		<div class="flex flex-col gap-1">
			<p class="font-bold text-nowrap">© {new Date().getFullYear()} Bacache</p>
			<div class="flex flex-wrap items-center gap-2">
				<a
					href={resolve('/changelog')}
					class="font-mono text-xs wrap-anywhere text-muted-foreground hover:underline"
				>
					{build}
				</a>
				{#if dirty}
					<StatusBadge text="DIRTY" color="orange" />
				{/if}
			</div>
		</div>
	</div>
	<p>
		Tento projekt je nezávislou iniciativou. Není oficiální službou systému
		<span class="italic">Bakaláři</span>, ani není nijak spojen se společností
		<span class="italic">BAKALÁŘI software s.r.o.</span>, není jí sponzorován, podporován ani
		schválen. Všechny registrované ochranné známky a názvy produktů jsou vlastnictvím společnosti
		<span class="italic">BAKALÁŘI software s.r.o.</span> či jejich příslušných vlastníků.
	</p>
</footer>
