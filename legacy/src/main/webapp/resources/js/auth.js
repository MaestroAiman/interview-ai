// Shared behaviour for login.xhtml and register.xhtml

function iaTogglePassword(icon) {
    var wrap = icon.closest('.field-icon-wrap')
    var input = wrap.querySelector('input[type=password], input[type=text].ia-pw')
    if (!input) return
    if (input.type === 'password') {
        input.type = 'text'
        input.classList.add('ia-pw')
        icon.classList.remove('bi-eye')
        icon.classList.add('bi-eye-slash')
    } else {
        input.type = 'password'
        icon.classList.remove('bi-eye-slash')
        icon.classList.add('bi-eye')
    }
}
