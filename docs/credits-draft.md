# Credits and third-party notices (draft for v1.0)

> **Status: working draft.** This file records intended acknowledgements and items to verify before the first public release. It is not yet the final third-party notices file. Do not describe a component as incorporated until the source review confirms that code or assets were actually used.

## Plume Launcher

We would like to thank the developers and contributors of **Plume Launcher** for their work on Android TV wallpaper handling and the ideas and implementation patterns that informed our own wallpaper system.

- Project: https://github.com/aradhyas8/Plume_Launcher
- License stated by the upstream repository: GNU General Public License v3.0 (GPL-3.0).
- Planned use: evaluate Plume's wallpaper picker, wallpaper-pack handling, video playback lifecycle, and phone-to-TV media import. Any code actually copied or adapted must be identified precisely in the final notices, with the relevant copyright and license notices preserved.
- Our project is independently designed. Plume is acknowledged as an upstream project and technical reference; this draft does not claim that every listed feature or file has been incorporated.

## Media and wallpaper assets

The license for Plume's source code does **not** automatically cover wallpaper images, video scenes, previews, or other media. Each asset must be checked separately before it is bundled, downloaded, or redistributed.

For every included asset, record at least:
- title or asset identifier;
- creator / copyright holder;
- original source URL;
- exact asset license and any attribution wording;
- whether redistribution and modification are permitted;
- any required changes, notices, or source links.

Candidate sources already identified for review include Wikimedia Commons, museum open-access collections, NASA material, and animated CC0 candidates. Inclusion is conditional on verifying the individual asset and its license. Do not assume that Apple or Amazon Aerial / ambient video scenes can be redistributed merely because a scene list or downloader is open source.

## Project-wide third-party acknowledgement policy

The same approach applies to **every** external repository used by this project, not only Plume. Whenever code, a component, a design asset, or a technical implementation is reused or adapted from another GitHub project, record the upstream project, exact source / version, license, required notices, and the changes made. Give the original maintainers and contributors appropriate credit. Only reuse material where the applicable license and its conditions permit the intended use.

## Before the v1.0 release

- Confirm which Plume source files or code sections, if any, were actually copied or adapted, and record the upstream version / commit.
- Preserve required copyright, license, and modification notices.
- Include the complete corresponding source code and GPL-3.0 license materials required for any GPL-covered portions distributed with the launcher.
- Confirm the licensing of every bundled or remotely fetched image, video, font, icon, and other third-party asset.
- Replace this draft with a reviewed, complete CREDITS.md and the appropriate LICENSE / NOTICE files before publishing v1.0.

## Acknowledgement

With thanks to the Plume Launcher maintainers and contributors for sharing their work with the open-source community:
https://github.com/aradhyas8/Plume_Launcher