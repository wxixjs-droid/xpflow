package dev.xpflow.world;

public interface OrbRenderExtras {
	boolean xpflow$active();

	void xpflow$set(boolean active, float offX, float offY, float offZ, float scale, float squash, float roll);

	float xpflow$offX();

	float xpflow$offY();

	float xpflow$offZ();

	float xpflow$scale();

	float xpflow$squash();

	float xpflow$roll();
}
