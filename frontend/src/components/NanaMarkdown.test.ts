import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import NanaMarkdown from './NanaMarkdown.vue'

describe('NanaMarkdown', () => {
  it('renders useful Markdown while removing unsafe HTML', () => {
    const wrapper = mount(NanaMarkdown, {
      props: {
        content: [
          '## 求职建议',
          '',
          '- **明确目标岗位**',
          '- 补齐 `TypeScript`',
          '',
          '<script>window.__unsafe = true</script>',
        ].join('\n'),
      },
    })

    expect(wrapper.get('h2').text()).toBe('求职建议')
    expect(wrapper.findAll('li')).toHaveLength(2)
    expect(wrapper.get('strong').text()).toBe('明确目标岗位')
    expect(wrapper.get('code').text()).toBe('TypeScript')
    expect(wrapper.find('script').exists()).toBe(false)
  })
})
