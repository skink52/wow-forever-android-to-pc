-- WoW Forever PC: scales the main action bar when the game runs on a PC screen (wow2pc's PC mode, where the
-- gamepad interface is off). /barscale 0.6 changes the size (saved per account); /barscale 1 is the normal size.
local DEFAULT_SCALE = 0.6
local pending = false

local function apply()
  local bar = MainMenuBar or MainActionBar
  if not bar or GetCVar("GamePadEnable") == "1" then return end
  -- The bar is a protected frame: it can't be resized in combat, so wait until combat ends.
  if InCombatLockdown() then pending = true return end
  pending = false
  bar:SetScale((WoWForeverPCDB and WoWForeverPCDB.barScale) or DEFAULT_SCALE)
end

local frame = CreateFrame("Frame")
frame:RegisterEvent("PLAYER_ENTERING_WORLD")
frame:RegisterEvent("PLAYER_REGEN_ENABLED")
frame:SetScript("OnEvent", function(_, event)
  if event == "PLAYER_REGEN_ENABLED" and not pending then return end
  apply()
end)

SLASH_WOWFOREVERPCBAR1 = "/barscale"
SlashCmdList.WOWFOREVERPCBAR = function(msg)
  local scale = tonumber(msg)
  if not scale or scale < 0.3 or scale > 1.5 then
    print("WoW Forever PC: /barscale <size>, from 0.3 to 1.5 (1 is normal size)")
    return
  end
  WoWForeverPCDB = WoWForeverPCDB or {}
  WoWForeverPCDB.barScale = scale
  apply()
end
