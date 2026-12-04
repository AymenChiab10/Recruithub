/** @type {import('tailwindcss').Config} */
export default {
  content: ["./index.html", "./src/**/*.{ts,tsx}"],
  darkMode: "class",
  theme: {
    extend: {
      colors: {
        ink: "#090d17",
        panel: "#111827",
        rest: "#67aaff",
        grpc: "#62e6bd",
        soap: "#ffb36b",
        violet: "#b5a2ff",
      },
      spacing: {
        18: "4.5rem",
        22: "5.5rem",
      },
      borderRadius: {
        control: "10px",
        card: "18px",
        panel: "24px",
      },
      fontFamily: {
        display: ["Space Grotesk", "sans-serif"],
        sans: ["DM Sans", "sans-serif"],
      },
      boxShadow: {
        glow: "0 0 40px rgb(103 170 255 / 0.13)",
        card: "0 18px 48px rgb(7 12 22 / 0.10)",
      },
      transitionDuration: {
        fast: "120ms",
        normal: "220ms",
        slow: "360ms",
      },
    },
  },
  plugins: [],
};
