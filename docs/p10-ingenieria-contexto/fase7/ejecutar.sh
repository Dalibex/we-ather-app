#!/usr/bin/env bash
# Uso: ejecutar.sh <a|b> <BASE|M1..M8>. Aplica la mutación, ejecuta los tests de rutas y lista los que fallan.
S="${P10_TRABAJO:?indica en P10_TRABAJO la carpeta con mut-a, mut-b y scripts}"
e=$1; m=$2; E=$(echo "$e" | tr a-z A-Z)
W="$S/mut-$e"; OUT="$S/resultados/$E-$m.txt"; mkdir -p "$S/resultados"
git -C "$W" checkout -q -- .
if [ "$m" != BASE ]; then
  r=$(python -I "$S/scripts/mutaciones.py" aplicar "$E" "$m" "$W/backend")
  if [ "$r" = "N/A" ]; then echo "N/A (no existe en $E)" > "$OUT"; exit 0; fi
fi
cd "$W/backend" && rm -rf target/surefire-reports target/failsafe-reports
./mvnw -q verify -Dspotbugs.skip=true -Dspotless.check.skip=true -Djacoco.skip=true \
  -Dtest='es.uma.weather.rutas.**' -Dit.test='es.uma.weather.rutas.*IT' \
  -Dsurefire.failIfNoSpecifiedTests=false -Dfailsafe.failIfNoSpecifiedTests=false \
  -Dmaven.test.failure.ignore=true > "$S/resultados/$E-$m.mvn.log" 2>&1
code=$?
{ echo "maven_exit=$code"; grep -q "COMPILATION ERROR" "$S/resultados/$E-$m.mvn.log" && echo "NO COMPILA"; python -I "$S/scripts/fallos.py" target; } > "$OUT"
git -C "$W" checkout -q -- .
