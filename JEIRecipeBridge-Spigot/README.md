# JEI Recipe Bridge for Spigot

This port is based on [Mrbysco's 26.2 branch](https://github.com/Mrbysco/JEIRecipeBridge/tree/26.2) and retains its MIT license. It uses the channels that the client advertises through Bukkit on the current backend connection. Spigot can send the recipes without Paper's client-brand API.

Run the build with Java 25. Pass the unpacked Spigot server's `bundler` directory and the ViaVersion JAR from the same environment.

```powershell
./build-spigot.ps1 -SpigotBundlerDirectory /path/to/bundler -ViaVersionJar /path/to/ViaVersion.jar
```

For a Fabric 26.3 client connecting to a Spigot 26.2 backend, compile a second copy with `-Minecraft 26.3` against a 26.3 bundler. Use `recipe-allowlist.py` to generate the shared vanilla recipe keys from the two unpacked Spigot JARs. Install the 26.3 build and DuiliSauce in a disposable Spigot 26.3 instance, then start the instance with these JVM properties before `-jar`.

```text
-Djeirecipebridge.exportFabric=/path/to/fabric-26.3.bin
-Djeirecipebridge.exportVanillaRecipes=/path/to/common-vanilla-recipes.txt
```

Include the resulting payload and its adjacent `.recipes` file in the 26.2 bridge build by passing `-Fabric26_3Payload /path/to/fabric-26.3.bin`. Re-export when the custom recipes change. The bridge checks the custom recipe IDs before sending the exported payload. Vanilla clients keep their normal recipe book. NeoForge recipe packets use the server's native game version.
