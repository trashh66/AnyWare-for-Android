<p align="center"><img src="app/src/main/res/drawable-nodpi/logo_mark.png" alt="AnyWare" width="200"></p>

AnyWare for Android finds where a film or show is streaming, including in other countries, on your Android phone or tablet.

Search for a title and AnyWare shows which of your apps have it. If one of them only has it abroad, AnyWare switches its built-in VPN to that country and opens the app on the title. The VPN uses WireGuard files from your own VPN provider.

It's free and there's no account to make. Looking for the Fire TV version? That's [AnyWare](https://github.com/trashh66/AnyWare).

## What you get

- One search bar for films and shows, with posters.
- Ways to watch, in order: apps on your device that have it in your country, apps that have it in a country you've added, then rent, buy or get the app if nothing streams it.
- Other places to watch. AnyWare also lists services you don't have that stream the title, and opens their web page, with the VPN switched on first if it's abroad.
- Opens the title directly when it can, using links from Wikidata or JustWatch. Otherwise it opens the app's search, or the app itself.
- A built-in VPN that checks you really appear to be in the right country, and tries your next config for that country if one fails.
- A VPN auto-off timer. 4 hours by default, or 1, 2, 8 hours or off.

Apps it knows: Netflix, Disney+, Prime Video, Apple TV, Max, Hulu, Paramount+, Peacock, BBC iPlayer, Crunchyroll, Tubi and Pluto TV, plus many more it can recommend.

## Will it work on my device?

AnyWare needs Android 9 or newer on an ARM phone or tablet, which covers nearly every Android device from the last few years. It runs in landscape and is built with tablets in mind. It works on phones too, but the screens are roomier on a tablet.

## Set it up

You'll need a VPN that gives you WireGuard files. Most paid VPNs do.

### 1. Install AnyWare

1. On your phone or tablet, open this address in the browser:
   `https://github.com/trashh66/AnyWare-for-Android/releases/latest/download/anyware-for-android.apk`
2. Open the downloaded file. If Android asks, allow your browser to install unknown apps, then go back and select Install.

New versions install over the old one, so you can repeat this to update.

### 2. Turn on search

Search needs a free key from TMDB, the film and TV database AnyWare uses.

1. Make a free account at [themoviedb.org](https://www.themoviedb.org/signup), then go to Settings > API and request a key. Pick "Personal" and fill in anything sensible. You get the key straight away.
2. In AnyWare, open Settings (the gear) > Setup and select Open setup page.
3. Paste the key into TMDB API key, check your home country and audio language, and select Save.

### 3. Connect your VPN

Find your VPN below and download a WireGuard file for each country you want. Then, in AnyWare, open Settings > Setup and select Choose .conf files.

| Your VPN | What to do |
|---|---|
| Proton VPN | On account.protonvpn.com, go to Downloads > WireGuard configuration. Download a file for each country you want. |
| Mullvad | On mullvad.net, go to Account > WireGuard configuration, pick your countries and download. Unzip it first. |
| Surfshark | On my.surfshark.com, go to VPN > Manual setup > Router > WireGuard. Download a file for each country. |
| PureVPN | In the Member Area, go to Manual Configuration, pick a country, choose WireGuard and download. |
| TorGuard | In the config generator, choose WireGuard, pick a server and generate. TorGuard's files expire, so make new ones if a country stops working. |
| IVPN, Windscribe, AirVPN, PrivadoVPN | Use the WireGuard config generator in your account. |
| Your own WireGuard server abroad | Use its config file. Streaming services rarely block home or rented servers. |

The first time AnyWare uses the VPN, Android asks you to allow it. Choose OK. If another VPN app is set to Always-on VPN in Android settings, turn that off first.

Tips:

- Get two files per country if you can. If a streaming service blocks one server, AnyWare tries the other.
- AnyWare works out which country each file is for. You don't need to rename anything.

## If something isn't working

A title opens, but the app says it isn't available. Streaming services can block VPN servers. Try another server or country.

The setup page won't load. Keep the Setup screen open while you use it, and make sure your device is on Wi-Fi.

Search finds nothing. Check your TMDB key is set. Settings shows it under This device.

## Your privacy

- AnyWare has no account, no ads and no tracking.
- VPN files are encrypted with the Android Keystore and stay on your device.
- The setup page only works on your home Wi-Fi, and only with the code AnyWare shows.

## For developers

### Building

You need JDK 17 or newer and the Android SDK with platform `android-37.2`.

```
echo "sdk.dir=/path/to/android-sdk" > local.properties
./gradlew :core:test :app:testDebugUnitTest
./gradlew :app:assembleRelease
```

To build your own TMDB key into the app, set the `TMDB_KEY` environment variable. Don't do this for builds you share, because the key can be pulled out of the app.

The key for the published APKs isn't in this repo. Without one, builds are signed with your local debug key. To use your own, set `ANYWARE_SIGNING_DIR` to a folder with `release.jks` and a `signing.properties` containing `storePassword` and `keyAlias`. `app/signing.lineage` isn't secret: it lets the current key update copies signed with the older one.

### Project layout

- `app`: the touch UI (Compose), setup page, VPN keep-alive and timer, test screens
- `core`: TMDB, Wikidata, JustWatch and IP-location clients, the list of streaming services, and recommendations
- `launcher`: finding installed apps and opening deep links and web pages
- `vpn`: the WireGuard tunnel and encrypted config store

## Credits

- Film and TV data from [TMDB](https://www.themoviedb.org). This product uses the TMDB API but is not endorsed or certified by TMDB.
- Where-to-watch data via TMDB, powered by [JustWatch](https://www.justwatch.com). Title links come from JustWatch's unofficial API, so they may stop working without notice.
- Streaming IDs from [Wikidata](https://www.wikidata.org).
- [WireGuard](https://www.wireguard.com) tunnel library (Apache 2.0).
- [Lexend](https://github.com/googlefonts/lexend) font (SIL Open Font License).

AnyWare isn't affiliated with Google, any VPN provider or any of the streaming services it links to. Using a VPN to reach another country's catalogue may break a streaming service's terms of use.

## Licence

AnyWare for Android is free software, released under the [GNU General Public License v3.0](LICENSE). You can use, change and share it. If you share a changed version, you have to release your source code under the same licence.
