import { Icon } from '../../components/ui/Icon';

interface Props {
  id: string;
  icon: string;
  type?: 'text' | 'email';
  value: string;
  onChange: (value: string) => void;
  placeholder: string;
  autoComplete: string;
}

/** Champ à icône des pages d'authentification, avec la classe has-value du legacy. */
export function TextField({ id, icon, type = 'text', value, onChange, placeholder, autoComplete }: Props) {
  return (
    <div className={`field-icon-wrap${value.length > 0 ? ' has-value' : ''}`}>
      <Icon name={icon} className="field-icon" />
      <input
        id={id}
        name={id}
        type={type}
        className="form-control-custom"
        placeholder={placeholder}
        autoComplete={autoComplete}
        required
        value={value}
        onChange={(e) => onChange(e.target.value)}
      />
    </div>
  );
}
