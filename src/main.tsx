import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { AccountProvider } from './auth/AccountContext';
import App from './App';
import './styles.css';

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <AccountProvider>
      <App />
    </AccountProvider>
  </StrictMode>,
);
