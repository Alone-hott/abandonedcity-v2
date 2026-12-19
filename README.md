# Abandoned Cities (Forge 1.20.1)

World type **Abandoned City / Заброшенный город** (Create World -> World Type).

* Own world generator (`AbandonedGenerator`): relief shaped from the climate noises, flat ground
  under cities and villages, no caves, no vanilla structures.
* Cities of 3 sizes (small / medium / giant) in a hierarchical road grid (avenues + streets),
  irregular parcels, zoning from downtown towers to houses and warehouses, lakes, parks, plazas,
  parking lots/garages, abandoned cars/vans/trucks, overgrowth and collapsed buildings.
  A giant city always stands at the world origin.
* Curved highways between cities (bridges, tunnels, sign gantries, wrecks).
* A ruined village with unpaved roads beside every highway.

Build: `./gradlew build` (or let GitHub Actions do it: .github/workflows/build.yml).
