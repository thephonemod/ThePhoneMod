package dev.thephonemod.voice;

import de.maxhenkel.voicechat.api.Position;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.ClientReceiveSoundEvent.EntitySound;
import de.maxhenkel.voicechat.api.events.ClientReceiveSoundEvent.LocationalSound;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.call.AudioIO;
import dev.thephonemod.call.NearbyMix;
import dev.thephonemod.call.NearbyPlaces;

public class PhoneVoicechat implements VoicechatPlugin {
    public String getPluginId() {
        return "thephonemod";
    }

    public void initialize(VoicechatApi api) {
        ThePhoneMod.voiceChatInstalled = true;
        ThePhoneMod.LOG.info("Simple Voice Chat found: nearby voices can be shared into The Phone Mod calls");
    }

    public void registerEvents(EventRegistration events) {
        events.registerEvent(EntitySound.class, e -> {
            float away = (float)NearbyPlaces.distanceTo(e.getEntityId());
            AudioIO.onNearbyVoice(e.getEntityId(), e.getRawAudio(), NearbyMix.gainFor(away, e.getDistance(), e.isWhispering()));
        });
        events.registerEvent(LocationalSound.class, e -> {
            Position at = e.getPosition();
            float away = at == null ? -1.0F : (float)NearbyPlaces.distanceTo(at.getX(), at.getY(), at.getZ());
            AudioIO.onNearbyVoice(e.getId(), e.getRawAudio(), NearbyMix.gainFor(away, e.getDistance(), false));
        });
    }
}
