{
  inputs = {
    nixpkgs.url = "https://channels.nixos.org/nixpkgs-unstable/nixexprs.tar.zst";
  };

  outputs = { self, nixpkgs }:
  let 
    pkgs = nixpkgs.legacyPackages.x86_64-linux;
    pname = "baa";
  in
  {
    packages.x86_64-linux.default = pkgs.stdenv.mkDerivation { 
      pname = pname;
      version = "1.0";
      src = ./.;

      nativeBuildInputs = [ pkgs.babashka pkgs.makeWrapper ];
      
      buildPhase = ''
        bb uberscript ${pname}.clj -m main
      '';

      installPhase = ''
        mkdir -p $out/bin $out/share/${pname}
        cp ${pname}.clj $out/share/${pname}/
        makeWrapper ${pkgs.babashka}/bin/bb $out/bin/${pname} \
          --add-flags "$out/share/${pname}/${pname}.clj"
      '';
    };
  };
}
