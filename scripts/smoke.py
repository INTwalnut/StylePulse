"""Browser smoke test. Run once against a fresh local demo instance, with no previous edits."""
from pathlib import Path
from playwright.sync_api import sync_playwright, expect
import os

url = 'http://127.0.0.1:8080'
out = Path(os.environ.get('SCREENSHOTS', 'screenshots'))
out.mkdir(exist_ok=True)
with sync_playwright() as pw:
    browser = pw.chromium.launch(executable_path=os.getenv('CHROMIUM_PATH'))
    page = browser.new_page(viewport={'width': 1440, 'height': 982}, locale='zh-CN')
    page.set_default_timeout(6000)
    errors = []
    page.on('pageerror', lambda e: errors.append(str(e)))

    def nav(name):
        page.get_by_role('link', name=name, exact=True).click()
        expect(page.locator('h1')).to_have_text(name)

    def button(name, index=0):
        page.get_by_role('button', name=name, exact=True).nth(index).click()

    def shot(name):
        page.screenshot(path=out / (name + '.png'), full_page=True)

    def board():
        return page.request.get(url + '/api/workbench').json()['data']

    def no_dialog():
        expect(page.locator('dialog')).to_have_count(0)

    try:
        page.goto(url)
        expect(page.locator('.metric').nth(2)).to_contain_text('660')
        expect(page.locator('.plot svg')).to_be_visible()
        assert board()['demo'], 'Requires demo mode'
        shot('overview')
        button('24 小时')
        expect(page.locator('.legend').first).to_contain_text('每 3 小时汇总')
        button('SH-2026-0001 详情')
        expect(page.locator('dialog')).to_contain_text('660')
        shot('detail')
        if os.environ.get('TEST_SHORTAGE'):
            button('创建决策单')
            button('驳回')
            no_dialog()
            assert board()['decisions'][0]['status'] == 'REJECTED'
            nav('产能排期')
            button('管理', 2)
            page.get_by_label('预占数量').fill('150')
            button('手动预占')
            expect(page.locator('dialog')).to_contain_text('预占成功')
            page.keyboard.press('Escape')
            no_dialog()
            nav('运营总览')
            button('SH-2026-0001 详情')
            button('创建决策单')
            button('批准并下发')
            no_dialog()
            expect(page.locator('tbody')).to_contain_text('待产能')
            assert board()['decisions'][0]['status'] == 'PENDING_CAPACITY'
            button('详情')
            button('重试预占')
            no_dialog()
            assert board()['decisions'][0]['status'] == 'PENDING_CAPACITY'
            assert len(board()['slots'][2]['holds']) == 1
            assert not errors, errors
            print('OK rejection, shortage, retry without extra holds')
            raise SystemExit(0)
        button('创建决策单')
        expect(page.locator('dialog')).to_contain_text('尺码分配')
        shot('approval')
        order = board()['decisions'][0]
        assert sum(i['qty'] for i in order['items']) == order['totalQty'] == 660
        button('批准并下发')
        no_dialog()
        expect(page.locator('tbody')).to_contain_text('已下发')
        assert any(h['status'] == 'CONFIRMED' and h['qty'] == 660 and h['decisionId'] == order['id']
                   for h in board()['slots'][2]['holds'])
        print('OK dispatch, SKU sum, confirmed capacity')
        nav('产能排期')
        shot('capacity')
        button('管理')
        page.get_by_label('预占数量').fill('23')
        button('手动预占')
        button('确认产能')
        expect(page.locator('dialog')).to_contain_text('产能已确认')
        page.keyboard.press('Escape')
        no_dialog()
        nav('决策复盘')
        page.get_by_placeholder('输入假设返单量').fill('726')
        button('对比方案')
        expect(page.locator('.summary')).to_contain_text('建议人工复核')
        print('OK manual reserve, confirm, comparison')
        nav('规则配置')
        button('编辑规则', 1)
        page.get_by_label('增长系数').fill('1.10')
        button('保存规则')
        no_dialog()
        expect(page.locator('.rule').nth(1)).to_contain_text('V4')
        assert board()['decisions'][0]['ruleVersion'] == 3
        nav('款式管理')
        page.get_by_placeholder('搜索款号、颜色或规则').fill('0002')
        expect(page.locator('tbody tr')).to_have_count(1)
        with page.expect_download() as info:
            button('导出 CSV')
        assert '0002' in info.value.path().read_text(encoding='utf-8-sig')
        button('SH-2026-0002 详情')
        button('调整库存')
        page.get_by_label('S 库存', exact=True).fill('18')
        button('保存库存')
        expect(page.get_by_role('button', name='调整库存')).to_be_visible()
        assert board()['styles'][1]['detail']['skus'][0]['availableStock'] == 18
        page.keyboard.press('Escape')
        no_dialog()
        print('OK rule version snapshot, filtering, CSV, inventory')
        for _ in range(2):
            button('录入销量')
            page.get_by_label('销量（件）').fill('7')
            page.locator('#sale-form input').last.fill('smoke-test-event')
            button('确认录入')
            if _ == 0:
                no_dialog()
            else:
                expect(page.locator('dialog')).to_contain_text('未重复累计')
                page.keyboard.press('Escape')
                no_dialog()
        nav('运营总览')
        expect(page.locator('.metric').first).to_contain_text('587')
        page.set_viewport_size({'width': 390, 'height': 844})
        button('展开导航')
        nav('款式管理')
        button('展开导航')
        nav('运营总览')
        expect(page.locator('.plot svg')).to_be_visible()
        if page.locator('.toast').count():
            button('关闭提示')
        page.mouse.move(0, 0)
        page.wait_for_timeout(450)
        shot('mobile')
        assert page.evaluate('document.documentElement.scrollWidth <= innerWidth')
        assert not errors, errors
        print('OK sales deduplication, mobile navigation, no JS errors')
    except Exception:
        print(page.locator('body').inner_text()[-600:], errors)
        shot('error')
        raise
    finally:
        browser.close()
