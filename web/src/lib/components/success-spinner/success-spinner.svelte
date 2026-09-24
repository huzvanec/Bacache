<script lang="ts" module>
	export interface SuccessSpinnerProps {
		/** null = probíhá, true = úspěch, false = chyba */
		success?: boolean | null;
		size?: number;
		loadingLabel?: string;
		successLabel?: string;
		errorLabel?: string;
	}
</script>

<script lang="ts">
	let {
		success = null,
		size = 96,
		loadingLabel = 'Načítám…',
		successLabel = 'Hotovo',
		errorLabel = 'Nepodařilo se'
	}: SuccessSpinnerProps = $props();

	const pending = $derived(success === null);
	const failed = $derived(success === false);
</script>

<!--
	SuccessSpinner
	- success === null  -> točí se modrý oblouk (SVG stroke = "border" kolečka)
	- success === true  -> zelený kroužek se dokreslí a vykreslí se fajfka
	- success === false -> červený kroužek se dokreslí a vykreslí se křížek (dva tahy za sebou)
	- pathLength="100" => hodnoty dasharray/dashoffset jsou v procentech dráhy
	- dasharray u fajfky/křížku je schválně 130 (> 100), aby přestřelení
	  pružinové křivky na konci neuříznulo kousek tahu
-->

<div
	role="status"
	aria-live="polite"
	class="inline-grid place-items-center"
	style="width: {size}px; height: {size}px"
>
	<svg
		viewBox="0 0 100 100"
		class="h-full w-full origin-center transition-transform duration-300
			ease-[cubic-bezier(0.34,1.56,0.64,1)] motion-reduce:transition-none {pending
			? 'scale-90'
			: 'scale-100'}"
	>
		<!-- podkladová dráha -->
		<circle cx="50" cy="50" r="42" pathLength="100" class="fill-none stroke-7 stroke-slate-200" />

		<!-- točící se oblouk (zakulacené konce) -->
		<circle
			cx="50"
			cy="50"
			r="42"
			pathLength="100"
			class="origin-center animate-[spin_0.6s_linear_infinite] transform-fill fill-none stroke-7
				stroke-sky-500 transition-opacity duration-150 [stroke-dasharray:22_78]
				[stroke-linecap:round] motion-reduce:animate-none {pending ? 'opacity-100' : 'opacity-0'}"
		/>

		<!-- dokreslení celého kroužku (start nahoře) -->
		<circle
			cx="50"
			cy="50"
			r="42"
			pathLength="100"
			class="origin-center -rotate-90 transform-fill fill-none stroke-7
				transition-[stroke-dasharray,stroke] duration-400 ease-[cubic-bezier(0.34,1.56,0.64,1)]
				[stroke-linecap:butt] motion-reduce:transition-none
				{failed ? 'stroke-rose-500' : 'stroke-emerald-500'}
				{pending ? '[stroke-dasharray:0_100]' : '[stroke-dasharray:100_0]'}"
		/>

		<!-- fajfka -->
		<path
			d="M31 51.5 L44.5 65 L70 36"
			pathLength="100"
			class="fill-none stroke-9 stroke-emerald-500 transition-[stroke-dashoffset] delay-150
				duration-300 ease-[cubic-bezier(0.34,1.56,0.64,1)] [stroke-dasharray:130]
				[stroke-linecap:round] [stroke-linejoin:round] motion-reduce:transition-none {success ===
			true
				? '[stroke-dashoffset:0]'
				: '[stroke-dashoffset:130]'}"
		/>

		<!-- křížek: první tah -->
		<path
			d="M36 36 L64 64"
			pathLength="100"
			class="fill-none stroke-9 stroke-rose-500 transition-[stroke-dashoffset] delay-150
				duration-250 ease-[cubic-bezier(0.34,1.56,0.64,1)] [stroke-dasharray:130]
				[stroke-linecap:round] motion-reduce:transition-none {failed
				? '[stroke-dashoffset:0]'
				: '[stroke-dashoffset:130]'}"
		/>

		<!-- křížek: druhý tah -->
		<path
			d="M64 36 L36 64"
			pathLength="100"
			class="fill-none stroke-9 stroke-rose-500 transition-[stroke-dashoffset] delay-300
				duration-250 ease-[cubic-bezier(0.34,1.56,0.64,1)] [stroke-dasharray:130]
				[stroke-linecap:round] motion-reduce:transition-none {failed
				? '[stroke-dashoffset:0]'
				: '[stroke-dashoffset:130]'}"
		/>
	</svg>

	<span class="sr-only">
		{pending ? loadingLabel : failed ? errorLabel : successLabel}
	</span>
</div>