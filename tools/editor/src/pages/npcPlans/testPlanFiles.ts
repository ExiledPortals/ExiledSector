export const PLANS_FILE = 'data/config/exiledSector/npc_build_plans.csv';
export const SLOTS_FILE = 'data/config/exiledSector/npc_slots.csv';
export const SHIP_BUILDS_FILE = 'data/config/exiledSector/npc_ship_builds.csv';
export const BUILDAROUNDS_FILE = 'data/config/exiledSector/npc_buildarounds.csv';
export const ELITE_PLANS_FILE = 'data/config/exiledSector/npc_elite_plans.csv';
export const FACTION_TECH_FILE = 'data/config/exiledSector/npc_faction_tech.csv';

function csvText(...lines: string[]): string {
  return lines.map((line) => `${line}\n`).join('');
}

export const PLAN_FILES: Record<string, string> = {
  [PLANS_FILE]: csvText(
    'plan,slot,share,note',
    'siege_line,artillery_anchor,0.4,',
    'siege_line,he_breaker,0.25,',
    'siege_line,carrier_support,0.2,',
    'siege_line,objective_runner,rest,',
    'black_ops_detachment,phase_striker,0.4,',
    'black_ops_detachment,objective_runner,rest,',
    'black_ops_detachment,shield_line,0.4,',
    'experimental_research_flotilla,beam_escort,0.4,',
    'experimental_research_flotilla,shield_line,rest,',
    'gaze_battery,beam_anchor,0.4,',
    'gaze_battery,hil_brawler,0.2,',
    'gaze_battery,graviton_escort,0.2,',
    'gaze_battery,objective_runner,rest,',
    'fighter_swarm,carrier,0.45,',
    'fighter_swarm,line_holder,0.28,',
    'fighter_swarm,frigate_escort,rest,',
    'daggerstorm,carrier,0.6,',
    'daggerstorm,line_holder,rest,',
  ),
  [SLOTS_FILE]: csvText(
    'slot,builds,tree_focus,officer_skills,buildaround,prefers_speed,note',
    'artillery_anchor,ballistic_artillery,,,,,',
    'he_breaker,he_breaker,,,,,',
    'carrier_support,fleet_carrier,,point_defense:0.5,pd_escort_carrier:1,,',
    'objective_runner,ballistic_runner; energy_runner,,,,yes,',
    'phase_striker,phase_striker,,,,,',
    'shield_line,shield_line,,,,,',
    'beam_escort,beam_escort,,,,,',
    'beam_anchor,beam_artillery,,,lions_gaze_battery,,',
    'hil_brawler,beam_brawler,,,scatter_overrides,,',
    'graviton_escort,beam_escort,,,lions_gaze_battery,,',
    'carrier,fleet_carrier; strike_carrier,,,,,',
    'line_holder,shield_line,,,,,',
    'frigate_escort,frigate_escort,,,,,',
  ),
  [SHIP_BUILDS_FILE]: csvText(
    'build,hulls,main,complement,range,role,job,pressure,spike,finisher,tree_focus,officer_skills,note',
    'ballistic_artillery,cruiser; capital,ballistic,missile,long,artillery,anchor,ballistic,missile,ballistic,long_range:2,gunnery_implants:2,',
    'he_breaker,destroyer; cruiser,ballistic,missile,mid,bastion,line,ballistic,missile,ballistic,ballistic:1.5,target_analysis:1.5,',
    'fleet_carrier,bays,strikecraft,ballistic,long,carrier,pure_carrier,strikecraft,strikecraft,strikecraft,strikecraft:2,point_defense:1,',
    'strike_carrier,bays,strikecraft,missile,long,missile,support,strikecraft,missile,missile,strikecraft:2,combat_endurance:1,',
    'ballistic_runner,frigate,ballistic,missile,mid,skirmisher,distraction,ballistic,missile,missile,mobility:2,helmsmanship:2,',
    'energy_runner,frigate,non_beam_energy,missile,mid,skirmisher,distraction,non_beam_energy,missile,missile,mobility:2,helmsmanship:2,',
    'phase_striker,phase,non_beam_energy,missile,close,phase_striker,strike,non_beam_energy,missile,missile,phase:2,field_modulation:2,',
    'shield_line,shield,ballistic,missile,mid,bastion,line,ballistic,missile,ballistic,shield:2,field_modulation:2,',
    'beam_artillery,cruiser; capital,beam,missile,long,artillery,anchor,beam,missile,missile,beam:2; long_range:1.5; shield:1,gunnery_implants:2; energy_weapon_mastery:1.5,',
    'beam_brawler,destroyer; cruiser,beam,non_beam_energy,close,brawler,strike,beam,beam,non_beam_energy,beam:2,energy_weapon_mastery:2,',
    'beam_escort,frigate; destroyer; cruiser,beam,missile,mid,support,escort,beam,missile,missile,beam:2,point_defense:1.5,',
    'frigate_escort,frigate,ballistic,missile,mid,skirmisher,escort,ballistic,missile,missile,mobility:2,helmsmanship:2,',
  ),
  [BUILDAROUNDS_FILE]: csvText(
    'buildaround,nodes,wings,personality,weapons,lean,tree_focus,officer_skills,affinity,hulls,root,wing_role,d_mods,preferred_hull_mods,critical_strike_chance,aura_count,aura_ships,auras,note',
    'lions_gaze_battery,lions_gaze; advanced_optics,,,beam>=0.5; beam+over_700>=0.5,,,,,,,,,,15,,,,',
    'scatter_overrides,safety_overrides; high_scatter_amplifier,,,beam>=0.5,,,,,,,,,,,,,,',
    'pd_escort_carrier,integrated_point_defense_ai; escort_package (if eligible),xyphos_wing,,point_defense>=0.3,,,,,,,,,,,1,1,,',
  ),
  [ELITE_PLANS_FILE]: csvText(
    'plan,tech,weapon_weights,roles,weapon_bias,tree_focus,officer_skills,splash_chance,auras,note',
    'siege_line,15,,artillery:2.5,,,,0.3,unique_determination:1.5,',
    'black_ops_detachment,90,,phase_striker:3,,,,0.3,unique_grace:3,',
    'experimental_research_flotilla,85,,skirmisher:2.5,,,,0.3,unique_haste:1.5,',
    'gaze_battery,65,,artillery:3,,,,0.3,unique_prismatic_cascade_emitter:3; unique_clarity:1.5,',
    'fighter_swarm,50,,carrier:3,,,,0.3,unique_clarity:3,',
    'daggerstorm,50,,carrier:3,,,,0.3,unique_clarity:3,',
  ),
  [FACTION_TECH_FILE]: csvText('faction,market,tech,note', 'hegemony,yes,,', 'sindrian_diktat,yes,,', 'tritachyon,yes,,', 'pirates,yes,,', 'lions_guard,yes,,'),
};
