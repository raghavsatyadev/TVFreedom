window.TVFREEDOM_SAMPLES = {
  cinema: {
    createSurface: {
      surfaceId: "tv-home",
      catalogId: "https://tvfreedom.dev/catalogs/tv-home/v1",
      theme: {
        backdrop: "cinema",
        accent: "#C6BFFF",
        bgColor: "#13101F",
        surfaceStyle: "glass",
        density: "balanced",
        themeMode: "dark",
      },
    },
    updateComponents: {
      root: "root",
      components: [
        { id: "root", component: "Column", gap: 18, children: ["bar", "hero", "apps"] },
        { id: "bar", component: "StatusBar", pillStyle: "glass", pills: ["inputs", "wifi", "settings", "apps"] },
        { id: "hero", component: "FocusSpotlight", variant: "cinematic", weight: 1 },
        {
          id: "apps",
          component: "AppGrid",
          mode: "dock",
          columns: 5,
          tileStyle: "glass",
          shape: "squircle",
          labels: "always",
        },
      ],
    },
  },
  minimal: {
    createSurface: {
      surfaceId: "tv-home",
      catalogId: "https://tvfreedom.dev/catalogs/tv-home/v1",
      theme: {
        backdrop: "minimal",
        accent: "#4CC29B",
        bgColor: "#0D0B16",
        surfaceStyle: "flat",
        density: "airy",
        themeMode: "dark",
      },
    },
    updateComponents: {
      root: "root",
      components: [
        { id: "root", component: "Column", gap: 20, children: ["bar", "clock", "apps"] },
        { id: "bar", component: "StatusBar", pillStyle: "minimal", pills: ["inputs", "wifi", "settings"] },
        { id: "clock", component: "ClockHero", variant: "editorial", size: "xl", weight: 1 },
        {
          id: "apps",
          component: "AppGrid",
          mode: "dock",
          columns: 4,
          tileStyle: "minimal",
          shape: "rounded",
          labels: "focus",
        },
      ],
    },
  },
  editorial: {
    createSurface: {
      surfaceId: "tv-home",
      catalogId: "https://tvfreedom.dev/catalogs/tv-home/v1",
      theme: {
        backdrop: "horizon",
        accent: "#E8A45C",
        bgColor: "#1B172B",
        surfaceStyle: "elevated",
        density: "balanced",
        themeMode: "dark",
      },
    },
    updateComponents: {
      root: "root",
      components: [
        { id: "root", component: "Column", gap: 16, children: ["bar", "body"] },
        { id: "bar", component: "StatusBar", pillStyle: "tonal", pills: ["inputs", "wifi", "settings", "apps"] },
        { id: "body", component: "Row", gap: 20, weight: 1, children: ["clock", "apps"] },
        { id: "clock", component: "ClockHero", variant: "stacked", size: "lg", weight: 2 },
        {
          id: "apps",
          component: "AppGrid",
          mode: "wall",
          columns: 4,
          weight: 3,
          tileStyle: "tinted",
          shape: "squircle",
          labels: "always",
        },
      ],
    },
  },
};
