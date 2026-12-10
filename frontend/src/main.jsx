import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { BrowserRouter } from "react-router-dom";
import App from "./App";
import { AuthProvider } from "@/hooks/auth";
import { ToastProvider } from "@/design-system/ui/Toast";
import { ConfirmProvider } from "@/design-system/ui/Confirm";
import { PrefsProvider } from "@/lib/prefs";
import { ThemeScope } from "@/theme/ThemeScope";
import "./index.css";

createRoot(document.getElementById("root")).render(
  <StrictMode>
    <BrowserRouter>
      <PrefsProvider>
      <ThemeScope>
        <ToastProvider>
          <ConfirmProvider>
            <AuthProvider>
              <App />
            </AuthProvider>
          </ConfirmProvider>
        </ToastProvider>
      </ThemeScope>
      </PrefsProvider>
    </BrowserRouter>
  </StrictMode>,
);
