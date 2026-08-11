/** @type {import('tailwindcss').Config} */
export default {
  content: ["./index.html", "./src/**/*.{js,ts,jsx,tsx}"],
  theme: {
    extend: {
      colors: {
        ink: {
          950: "#0b1220",
          900: "#111827",
          800: "#1a2332",
          700: "#243044",
        },
        accent: {
          DEFAULT: "#1d6b5c",
          light: "#2a9a84",
          muted: "#d7efe9",
        },
        sand: {
          50: "#f7f5f1",
          100: "#efebe3",
        },
      },
      fontFamily: {
        display: ['"Source Serif 4"', "Georgia", "serif"],
        sans: ['"IBM Plex Sans"', "system-ui", "sans-serif"],
      },
      boxShadow: {
        soft: "0 12px 40px rgba(11, 18, 32, 0.08)",
      },
    },
  },
  plugins: [],
};
