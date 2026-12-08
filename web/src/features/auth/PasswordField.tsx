import { useState, type KeyboardEvent } from 'react';
import { Icon } from '../../components/ui/Icon';

interface Props {
  id: string;
  value: string;
  onChange: (value: string) => void;
  placeholder: string;
  autoComplete: string;
}

/** Champ mot de passe d'auth.js : icône, classe has-value et bascule de visibilité (iaTogglePassword). */
export function PasswordField({ id, value, onChange, placeholder, autoComplete }: Props) {
  const [visible, setVisible] = useState(false);
  const toggle = () => setVisible((v) => !v);
  const onKey = (event: KeyboardEvent) => {
    if (event.key === 'Enter' || event.key === ' ') {
      event.preventDefault();
      toggle();
    }
  };
  return (
    <div className={`field-icon-wrap${value.length > 0 ? ' has-value' : ''}`}>
      <Icon name="lock" className="field-icon" />
      <input
        id={id}
        name={id}
        type={visible ? 'text' : 'password'}
        className={`form-control-custom${visible ? ' ia-pw' : ''}`}
        placeholder={placeholder}
        autoComplete={autoComplete}
        required
        value={value}
        onChange={(e) => onChange(e.target.value)}
      />
      <i
        className={`bi ${visible ? 'bi-eye-slash' : 'bi-eye'} field-icon-toggle`}
        role="button"
        tabIndex={0}
        aria-label={visible ? 'Hide password' : 'Show password'}
        aria-pressed={visible}
        onClick={toggle}
        onKeyDown={onKey}
      />
    </div>
  );
}
