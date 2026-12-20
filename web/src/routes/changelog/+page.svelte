<script lang="ts" module>
	const INTERNAL_KEY = 'changelog-internal';
	// Top of the area where a version counts as in view; just below the `scroll-mt-*` of the versions.
	const VIEW_TOP_PX = 20;
	const VIEW_TOP_PX_MOBILE = 52;
	const HASH_DELAY_MS = 150;
	// Fallback for browsers without `scrollend` and for a scroll that doesn't move.
	const SCROLL_END_TIMEOUT_MS = 1000;
	// The observer may still report the last scrolled frame after `scrollend`.
	const SCROLL_SETTLE_MS = 100;
</script>

<script lang="ts">
	import { replaceState } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { markChangelogSeen } from '$lib/changelog-seen.svelte';
	import VersionEntry from '$lib/components/changelog/version-entry.svelte';
	import VersionList from '$lib/components/changelog/version-list.svelte';
	import Footer from '$lib/components/footer/footer.svelte';
	import Header from '$lib/components/header/header.svelte';
	import Button from '$lib/components/ui/button/button.svelte';
	import * as Drawer from '$lib/components/ui/drawer';
	import { Label } from '$lib/components/ui/label';
	import { Switch } from '$lib/components/ui/switch';
	import { cn } from '$lib/utils';
	import { ChevronDownIcon } from '@lucide/svelte';
	import { onMount } from 'svelte';
	import { prefersReducedMotion } from 'svelte/motion';
	import { MediaQuery } from 'svelte/reactivity';
	import changelog from 'virtual:changelog';

	const isLg = new MediaQuery('min-width: 64rem');

	let showInternal = $state(localStorage.getItem(INTERNAL_KEY) !== 'false');

	const linkedVersion = changelog.find((v) => `#${v.version}` === window.location.hash)?.version;
	/** The version currently in view. */
	let active = $state<string | null>(linkedVersion ?? changelog[0]?.version ?? null);

	let feedRef = $state<HTMLElement | null>(null);

	// Mobile only: the version drawer, the same pattern as the picker on the timetable page.
	let barRef = $state<HTMLElement | null>(null);
	let versionButtonRef = $state<HTMLButtonElement | null>(null);
	let drawerOpen = $state(false);
	let drawerTop = $state(0);
	// The header and the bar stay above the drawer while it is visible, including its closing animation.
	let drawerVisible = $state(false);
	let selectedInDrawer: string | null = null;

	function trackDrawerVisible() {
		drawerVisible = true;
		return () => {
			drawerVisible = false;
			// Only now: the page can't be scrolled reliably while the drawer locks it.
			if (selectedInDrawer) scrollToVersion(selectedInDrawer);
			selectedInDrawer = null;
		};
	}

	function toggleDrawer() {
		drawerTop = barRef?.getBoundingClientRect().bottom ?? 0;
		drawerOpen = !drawerOpen;
	}

	function selectFromDrawer(version: string) {
		selectedInDrawer = version;
		drawerOpen = false;
	}

	$effect(() => {
		if (isLg.current) drawerOpen = false;
	});

	let hashTimeout: number | undefined;
	function setActive(version: string) {
		active = version;
		// Delayed: browsers limit how often the history may be updated.
		clearTimeout(hashTimeout);
		hashTimeout = window.setTimeout(() => {
			replaceState(resolve(`/changelog#${version}`), {});
		}, HASH_DELAY_MS);
	}

	// While scrolling to a chosen version, the versions on the way must not become active. Neither may the
	// one above a short last version, which can't be scrolled all the way to the top.
	let scrollingToVersion = false;
	let scrollTimeout: number | undefined;
	function endScrollToVersion(delayMs: number) {
		clearTimeout(scrollTimeout);
		scrollTimeout = window.setTimeout(() => (scrollingToVersion = false), delayMs);
	}
	function startScrollToVersion() {
		scrollingToVersion = true;
		endScrollToVersion(SCROLL_END_TIMEOUT_MS);
	}

	function scrollToVersion(version: string) {
		startScrollToVersion();
		setActive(version);
		document
			.getElementById(version)
			?.scrollIntoView({ behavior: prefersReducedMotion.current ? 'auto' : 'smooth' });
	}

	// scrollspy: the first version in view is the active one
	$effect(() => {
		if (!feedRef) return;

		const inView: Record<string, boolean> = {};
		const observer = new IntersectionObserver(
			(entries) => {
				for (const entry of entries) inView[entry.target.id] = entry.isIntersecting;
				if (scrollingToVersion) return;
				const first = changelog.find((v) => inView[v.version]);
				if (first && first.version !== active) setActive(first.version);
			},
			{ rootMargin: `-${isLg.current ? VIEW_TOP_PX : VIEW_TOP_PX_MOBILE}px 0px 0px 0px` }
		);
		for (const section of feedRef.querySelectorAll(':scope > section')) observer.observe(section);

		return () => observer.disconnect();
	});

	onMount(() => {
		markChangelogSeen();

		// SvelteKit scrolls to the hash itself
		if (linkedVersion) startScrollToVersion();

		// the title from app.html is used everywhere else
		const previousTitle = document.title;
		document.title = 'Changelog';

		return () => {
			document.title = previousTitle;
			clearTimeout(hashTimeout);
			clearTimeout(scrollTimeout);
		};
	});
</script>

<svelte:window onscrollend={() => endScrollToVersion(SCROLL_SETTLE_MS)} />

<div class="flex min-h-svh w-full flex-col">
	<div class={cn('bg-background', drawerVisible && 'relative z-60')}>
		<Header />
	</div>

	{#if !isLg.current && active}
		<div
			bind:this={barRef}
			class={cn(
				'sticky top-0 z-20 flex h-12 items-center bg-background px-5',
				drawerVisible && 'pointer-events-auto z-60'
			)}
		>
			<Button
				bind:ref={versionButtonRef}
				variant="outline"
				class="w-full justify-between"
				aria-haspopup="dialog"
				aria-expanded={drawerOpen}
				onclick={toggleDrawer}
			>
				Verze {active}
				<ChevronDownIcon
					class={cn('opacity-50 transition-transform', drawerOpen && 'rotate-180')}
				/>
			</Button>
		</div>
		<!-- noBodyStyles: in Safari vaul would make the body fixed, which breaks the sticky bar -->
		<Drawer.Root bind:open={drawerOpen} direction="top" noBodyStyles>
			<Drawer.Content
				class="data-[vaul-drawer-direction=top]:max-h-none"
				style="top: {drawerTop}px; max-height: calc(85dvh - {drawerTop}px);"
				onOpenAutoFocus={(e) => e.preventDefault()}
				onInteractOutside={(e) => {
					// the version button toggles the drawer itself
					if (versionButtonRef?.contains(e.target as Node)) e.preventDefault();
				}}
			>
				<Drawer.Title class="sr-only">Výběr verze</Drawer.Title>
				<!-- vaul treats scrolling inside a top drawer as dragging it: only the handle drags -->
				<div class="min-h-0 flex-1 overflow-y-auto p-4" data-vaul-no-drag>
					<VersionList {active} onSelect={selectFromDrawer} />
				</div>
				<!-- drag handle; the generated one is only drawn for bottom drawers -->
				<div class="shrink-0 pt-1 pb-3" {@attach trackDrawerVisible}>
					<div class="mx-auto h-1 w-[100px] rounded-full bg-muted"></div>
				</div>
			</Drawer.Content>
		</Drawer.Root>
	{/if}

	<div class="mx-auto flex w-full max-w-6xl flex-1 gap-10 px-5 pt-4 pb-16 lg:pt-10">
		{#if isLg.current}
			<nav
				aria-label="Verze"
				class="sticky top-4 max-h-[calc(100svh-2rem)] w-56 shrink-0 self-start overflow-y-auto p-1"
			>
				<VersionList {active} onSelect={scrollToVersion} />
			</nav>
		{/if}
		<main class="flex min-w-0 flex-1 flex-col gap-8">
			<div class="flex flex-wrap items-center justify-between gap-x-6 gap-y-3">
				<h1 class="font-heading text-3xl lg:text-4xl">Changelog</h1>
				<div class="flex items-center gap-2">
					<Switch
						id="show-internal"
						bind:checked={
							() => showInternal,
							(checked) => {
								showInternal = checked;
								localStorage.setItem(INTERNAL_KEY, String(checked));
							}
						}
					/>
					<Label for="show-internal">Zobrazit interní změny</Label>
				</div>
			</div>
			<div bind:this={feedRef} class="flex flex-col gap-12">
				{#each changelog as version (version.version)}
					<VersionEntry {version} {showInternal} />
				{/each}
			</div>
		</main>
	</div>
	<Footer />
</div>
