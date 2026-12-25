import { defineConfig, searchForWorkspaceRoot } from 'vite';
import { fileURLToPath } from 'node:url';

const examples = fileURLToPath(new URL('../src/main/resources/processes/', import.meta.url));

export default defineConfig({
  server: {
    fs: { allow: [searchForWorkspaceRoot(process.cwd()), examples] }
  }
});
