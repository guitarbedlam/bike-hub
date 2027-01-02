'use strict';
/* Simple stand-in icons, matched to a tile by its name. A tile without one shows its first
   letter on its own color from tiles.json, so new tiles work without touching this file.
   Drawn on a 24 x 24 grid: fill and fill2 are filled shapes, line is a stroked one. */
window.BIKE_ICONS = {
  'Netflix': { bg: '#111214', ink: '#e50914', text: 'N', size: 150 },
  'YouTube TV': { bg: '#ffffff', ink: '#f00000', fill: 'M4 4.500h16a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-9a2 2 0 0 1 2-2ZM8 19h8v1.800H8Z', fill2: 'M10 8l5.200 3L10 14Z' },
  'YouTube': { bg: '#ffffff', ink: '#f00000', fill: 'M5 5h14a3 3 0 0 1 3 3v8a3 3 0 0 1-3 3H5a3 3 0 0 1-3-3V8a3 3 0 0 1 3-3Z', fill2: 'M10 9l5.200 3L10 15Z' },
  'Plex': { bg: '#24282d', ink: '#ebaf00', fill: 'M7 3h5.500l5.500 9-5.500 9H7l5.500-9Z' },
  'Prime Video': { bg: '#0f6fd1', text: 'prime', size: 66 },
  'Disney+': { bg: '#12246b', text: 'D+', size: 100 },
  'Spotify': { bg: '#1ed760', ink: '#101512', line: 'M4 8.500c5.500-1.600 11.500-1 16 1.600M5 12.800c4.600-1.200 9.600-.7 13.400 1.500M6 16.800c3.800-.9 7.600-.5 10.800 1.300' },
  'Browser': { bg: '#1687f0', ink: '#ff453a', fill: 'M18 6l-4.300 7.700-3.400-3.400Z', fill2: 'M6 18l4.300-7.700 3.400 3.400Z' },
  'All apps': { bg: '#5b6472', line: 'M5 5h4v4H5ZM15 5h4v4h-4ZM5 15h4v4H5ZM15 15h4v4h-4Z' },
  'Controls': { bg: '#0a7aea', line: 'M4 8h9M19 8h1M4 16h1M11 16h9M16 5.500a2.500 2.500 0 1 0 0 5 2.500 2.500 0 0 0 0-5ZM8 13.500a2.500 2.500 0 1 0 0 5 2.500 2.500 0 0 0 0-5Z' },
  'Settings': { bg: '#727884', line: 'M12 8.500a3.500 3.500 0 1 0 0 7 3.500 3.500 0 0 0 0-7ZM12 2.500v3M12 18.500v3M2.500 12h3M18.500 12h3M5.300 5.300l2.100 2.100M16.600 16.600l2.100 2.100M18.700 5.300l-2.100 2.100M7.400 16.600l-2.100 2.100' },
  'Reload': { bg: '#d9560b', line: 'M19.500 12a7.500 7.500 0 1 1-2.200-5.300L19.500 9M19.500 4v5h-5' }
};
