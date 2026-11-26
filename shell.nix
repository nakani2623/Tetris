{ pkgs ? import (builtins.fetchTarball
  "https://github.com/NixOS/nixpkgs/archive/nixos-unstable.tar.gz"
) {} }:

let
  libs = with pkgs; [
    gtk3 glib pango cairo gdk-pixbuf atk
    libx11 libxext libxrender libxtst libxi libxxf86vm
    mesa libGL
    fontconfig freetype
    ffmpeg_7
  ];
in
pkgs.mkShell {
  packages = with pkgs; [
    temurin-bin-26
  ] ++ libs;
  JAVA_HOME = pkgs.temurin-bin-26.home;
  shellHook = ''
    export LD_LIBRARY_PATH="${pkgs.lib.makeLibraryPath libs}:$LD_LIBRARY_PATH"
  '';
  
}

