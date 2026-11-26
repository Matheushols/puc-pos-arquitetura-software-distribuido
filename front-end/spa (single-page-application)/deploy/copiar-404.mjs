// GitHub Pages has no rewrites: serving index.html as 404.html makes
// direct links such as /evento/:id boot the app instead of a 404 page.
import { copyFileSync } from 'node:fs';

copyFileSync('dist/index.html', 'dist/404.html');
