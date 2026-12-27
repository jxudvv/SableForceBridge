# Sable Force Bridge

[简体中文](README.md) | English

**See more of the forces acting on your vehicle in Create Aeronautics and compatible add-ons.**

Does your rocket’s thrust line pass through its center of mass? Which sections of the tracks still support your vehicle as it climbs a slope? Sable Force Bridge adds missing force arrows to your existing display so you can see each force’s magnitude, direction, and point of application. The mod only changes the display. It applies no extra forces to your vehicle.

**This mod was created entirely with GPT 6.3 Astra.**

## How to use

Open the contraption diagram in **Create Aeronautics**, or switch to the force view in **Schematician’s Goggles** or **Create: Cyber Goggles**. Use the group filters to select the forces you want to see.

| Force group | What the arrows show |
| --- | --- |
| Propulsion | Thrust from Cosmonautics rocket engines, gimballed engines, and RCS thrusters, plus marine engines from High Seas |
| Drag | An **estimate** of global linear damping at the vehicle’s center of mass, alongside the existing aerodynamic drag arrows |
| Mechanical · Orange | Forces from springs, wheel suspension, tracks, standard pneumatic cylinders, universal joints, and similar components |
| Unclassified · Cyan | Other forces the mod detects but cannot yet trace to a specific source |
| Constraint Reactions · Green | Estimated linear reactions at the anchors of fixed joints (such as Docking Connectors) and rotary joints (such as Swivel Bearings), including the reaction when the Physics Staff locks a body in Creative mode (experimental) |
| Residual Force · Yellow | Net force estimated from velocity change, minus gravity and recorded forces. The arrow starts at the center of mass (experimental). |

## Tracking settings

Edit `sable_force_bridge-server.toml` in your single-player instance or on the multiplayer server. The defaults enable constraint reactions and disable residual force.

```toml
trackConstraintReactions = true
trackResidualForce = false
```

With both enabled, the calculation subtracts recorded joint reactions. Disabling reaction tracking leaves their contribution in the residual. Hiding a group in the diagram or goggles only changes its visibility.

## Display limits

The refresh rate depends on the display tool. Brief forces may appear for only an instant.

Joint reactions may be missing on vehicles supported by wheels or tracks. Rapid rotation, impacts, and off-center loads may cause large errors in estimated reactions. Sleeping bodies may retain the last reading.

The residual may include ground support, collisions, friction, buoyancy, and errors in other force estimates. Forces can cancel out. The arrow cannot identify their individual sources or application points. Purely rotational effects such as angular damping and joint torques are outside the scope of this display.

## Compatibility and installation

- Minecraft Java Edition 1.21.1, NeoForge 21.1.234 or later, and Java 21.
- Sable 2.x, starting with 2.0.2.
- Install the mod on both the server and the client. **Multiplayer has undergone preliminary testing on a dedicated server. You may still encounter bugs.**

## License

This project is licensed under the [MIT License](LICENSE). Include the copyright and permission notices in all copies or substantial portions of the software.
