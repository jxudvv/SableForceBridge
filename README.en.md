# Sable Force Bridge

[简体中文](README.md) | English

**See more of the forces acting on your vehicle in Create Aeronautics and compatible add-ons.**

Does your rocket’s thrust line pass through its center of mass? Which sections of the tracks still support your vehicle as it climbs a slope? Sable Force Bridge adds missing force arrows to your existing display so you can see each force’s magnitude, direction, and point of application. The mod only changes the display. It applies no extra forces to your vehicle.

**This mod was created entirely with GPT 6.3 Astra.**

## How to use

Open the contraption diagram in **Create Aeronautics**, or switch to the force view in **Schematician’s Goggles** or **Create: Cyber Goggles**. Use the group filters to select the forces you want to see. The display updates at the tool’s refresh rate, so brief forces may only flash on screen.

| Force group | What the arrows show |
| --- | --- |
| Propulsion | Sable’s existing Propulsion group now includes thrust from Cosmonautics rocket engines, gimballed engines, and RCS thrusters, plus marine engines from High Seas |
| Drag | An **estimate** of global linear damping at the vehicle’s center of mass, alongside the existing aerodynamic drag arrows |
| Mechanical · Orange | Forces from springs, wheel suspension, tracks, standard pneumatic cylinders, universal joints, and similar components |
| Unclassified · Cyan | Other forces the mod detects but cannot yet trace to a specific source |
| Constraint Reactions · Green | **Estimated** linear reactions at the anchors of fixed joints (such as Docking Connectors) and rotary joints (such as Swivel Bearings), plus the force that holds a body in place when you lock it with the Physics Staff in Creative mode |
| Fluid Buoyancy · Blue | **Tracking may affect performance.** **Estimated** buoyancy in water and lava. The arrow starts at the center of buoyancy (experimental). |
| Fluid Drag · Purple | **Tracking may affect performance.** The mod **estimates** net drag from the movement and rotation of submerged blocks. The arrow starts at the center of mass and omits torque (experimental). |
| Residual Force · Yellow | The net force inferred from velocity changes after subtracting gravity and recorded forces. The arrow starts at the center of mass. |

Rapid rotation, impacts, and off-center loads can cause large errors in estimated constraint reactions. The residual may include ground support, collisions, friction, untracked forces, and errors in other force estimates. The display omits purely rotational effects such as angular damping and joint torques.

## Tracking settings

Edit `sable_force_bridge-server.toml` in your single-player instance or on the multiplayer server. By default, the mod tracks constraint reactions and residual force. Fluid buoyancy and fluid drag are off by default. Hiding a group in the diagram or goggles does not stop tracking.

Forces you stop tracking may contribute to the residual. The residual calculation only subtracts tracked forces that meet the display threshold.

**Fluid tracking can increase server tick time, especially on large vehicles.** With the default limits, fluid tracking covers bodies whose local bounding boxes occupy at most **32,768 cells**. Each body gets up to twice that limit in liquid cell checks per game tick, or **65,536 checks** by default. The mod skips the entire fluid estimate if either limit is exceeded, hull chunk data is unavailable, or a required world chunk is unloaded.

## Known issues

- **Constraint reactions can be missing on vehicles supported by wheels or tracks.** When such a vehicle suspends another body from a Docking Connector, the estimated reaction at the suspended end can be close to zero.
- **Create Deep Seas floaters can affect buoyancy estimates.** Vehicles with floaters may show an additional residual force.
- **Sleeping bodies may show an incorrect residual force.** Sable can put a slow-moving body to sleep before its forces balance, affecting some force estimates.

## Reporting bugs

Please include the following in your report.

- Versions of Minecraft, NeoForge, Sable, Sable Force Bridge, and any relevant add-ons.
- Whether you were playing in single-player or on a dedicated server.
- A description of the issue, steps to reproduce it, what you expected, and what happened.
- Screenshots or a video, and a vehicle schematic if available.
- The log from a session in which you reproduced the issue with debug logging enabled. If the game crashed, include the crash report as well.

Check logs for personal information before sharing them. For multiplayer issues, enable debugging on the server and include the server log.

For incorrect force values, double counting, or missing forces, enable **Log detailed force tracking** under **Debug**. For fluid force issues, also enable **Log fluid cache invalidations** and **Log fluid scan statistics**.

**Debug logging can affect performance and produce large log files. Turn it off after reproducing the issue.**

## Compatibility and installation

- Minecraft Java Edition 1.21.1, NeoForge 21.1.234 or later, and Java 21.
- Sable 2.x, starting with 2.0.2.
- Install the mod on both the server and the client. **Multiplayer has undergone preliminary testing on a dedicated server. You may still encounter bugs.**

## License

This project is licensed under the [MIT License](LICENSE). Include the copyright and permission notices in all copies or substantial portions of the software.
