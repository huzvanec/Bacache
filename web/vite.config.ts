import tailwindcss from '@tailwindcss/vite';
import { sveltekit } from '@sveltejs/kit/vite';
import { defineConfig, searchForWorkspaceRoot } from 'vite';
import { getBuildInfo } from './vite/build-info.js';
import { changelog, CHANGELOG_PATH } from './vite/changelog.ts';

export default defineConfig({
	plugins: [tailwindcss(), changelog(), sveltekit()],
	define: {
		__BUILD_INFO__: JSON.stringify(getBuildInfo())
	},
	server: {
		fs: {
			// the changelog is the only file outside web/ that the dev server may read
			allow: [searchForWorkspaceRoot(process.cwd()), CHANGELOG_PATH]
		},
		proxy: {
			'/api': {
				target: 'http://localhost:8080',
				changeOrigin: true,
				secure: false,
				rewrite: (path) => path.replace(/^\/api/, '')
			}
		}
	}
});
